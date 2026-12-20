package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.dto.MeetingDTO;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingStatusLog;
import com.gzu.meeting.mapper.MeetingMapper;
import com.gzu.meeting.mapper.ViewQueryMapper;
import com.gzu.meeting.service.MeetingService;
import com.gzu.meeting.service.MeetingStatusLogService;
import com.gzu.meeting.vo.MeetingDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 会议核心业务接口：预约、编辑、审批、取消、条件查询、动态 SQL 与分页。 */
@Tag(name = "会议预约", description = "会议预约、审批流转、条件查询与分页")
@Validated
@RestController
@RequestMapping("/meetings")
public class MeetingController {

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingMapper meetingMapper;

    @Autowired
    private MeetingStatusLogService statusLogService;

    @Autowired
    private ViewQueryMapper viewQueryMapper;

    @Autowired
    private DataScope dataScope;

    @Operation(summary = "会议列表", description = "可按会议室、状态、类型筛选；普通工作人员只能看到本人发起或参与的会议")
    @GetMapping
    public Result<List<Meeting>> list(@RequestParam(required = false) Integer roomId,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String type) {
        meetingService.syncExpiredMeetings();
        return Result.success(meetingService.list(buildWrapper(roomId, status, type)));
    }

    @Operation(summary = "会议分页", description = "分页插件改写为 count 与 limit 两条 SQL")
    @GetMapping("/page")
    public Result<IPage<Meeting>> page(@RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "5") int pageSize,
                                       @RequestParam(required = false) Integer roomId,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String type) {
        meetingService.syncExpiredMeetings();
        Page<Meeting> page = new Page<>(pageNum, pageSize);
        return Result.success(meetingService.page(page, buildWrapper(roomId, status, type)));
    }

    /** 条件构造器：条件为 true 才拼接；普通工作人员追加“本人发起或参与”的数据范围 */
    private LambdaQueryWrapper<Meeting> buildWrapper(Integer roomId, String status, String type) {
        LoginUser user = CurrentUserContext.get();
        Set<Integer> visible = dataScope.visibleMeetingIds(user);
        LambdaQueryWrapper<Meeting> wrapper = new LambdaQueryWrapper<Meeting>()
                .eq(roomId != null, Meeting::getRoomId, roomId)
                .eq(StringUtils.hasText(status), Meeting::getMeetingStatus, status)
                .eq(StringUtils.hasText(type), Meeting::getMeetingType, type)
                .orderByDesc(Meeting::getStartTime);
        if (visible != null) {
            if (visible.isEmpty()) {
                wrapper.eq(Meeting::getMeetingId, -1);
            } else {
                wrapper.in(Meeting::getMeetingId, visible);
            }
        }
        return wrapper;
    }

    @Operation(summary = "会议详情", description = "普通工作人员只能查看本人发起或参与的会议")
    @GetMapping("/{id}")
    public Result<Meeting> getById(@PathVariable Integer id) {
        meetingService.syncExpiredMeetings();
        Meeting meeting = meetingService.getById(id);
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        ensureVisible(meeting);
        return Result.success(meeting);
    }

    @Operation(summary = "会议详情（多表关联 VO）", description = "读取视图 v_meeting_detail，一条 SQL 返回会议室名称、发起人与部门，避免 N+1 查询；普通工作人员按数据范围校验")
    @GetMapping("/{id}/detail")
    public Result<MeetingDetailVO> detail(@PathVariable Integer id) {
        MeetingDetailVO vo = viewQueryMapper.selectMeetingDetail(id);
        if (vo == null) {
            throw new BusinessException(404, "会议不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (user != null && !dataScope.canSeeMeeting(user, id)) {
            throw new BusinessException(403, "只能查看本人发起或参与的会议，或本部门发起的会议");
        }
        return Result.success(vo);
    }

    @Operation(summary = "会议状态变更日志", description = "按时间正序返回处理人、变更前后状态、时间与备注；普通工作人员只能查看可见会议")
    @GetMapping("/{id}/status-logs")
    public Result<List<MeetingStatusLog>> statusLogs(@PathVariable Integer id) {
        Meeting meeting = meetingService.getById(id);
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        ensureVisible(meeting);
        return Result.success(statusLogService.listByMeeting(id));
    }

    @Operation(summary = "动态 SQL 多条件查询", description = "MeetingMapper.xml 用 where/if 拼接会议室、类型、状态与标题关键字")
    @GetMapping("/byOptions")
    public Result<List<Meeting>> byOptions(@RequestParam(required = false) Integer roomId,
                                           @RequestParam(required = false) String type,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword) {
        meetingService.syncExpiredMeetings();
        return Result.success(filterVisible(meetingMapper.selectByOptions(roomId, type, status, keyword)));
    }

    @Operation(summary = "状态集合查询", description = "XML foreach 拼接 IN 条件，statusList 用逗号分隔")
    @GetMapping("/byStatusList")
    public Result<List<Meeting>> byStatusList(@RequestParam String statusList) {
        meetingService.syncExpiredMeetings();
        return Result.success(filterVisible(meetingMapper.selectByStatusList(Arrays.asList(statusList.split(",")))));
    }

    @Operation(summary = "导出会议 CSV", description = "按当前筛选条件导出会议列表为 UTF-8 CSV 文件，普通工作人员只导出本人发起或参与的会议")
    @GetMapping("/export")
    public void export(@RequestParam(required = false) Integer roomId,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String type,
                       HttpServletResponse response) throws IOException {
        meetingService.syncExpiredMeetings();
        List<Meeting> rows = filterVisible(meetingService.list(buildWrapper(roomId, status, type)));
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=meetings.csv");
        PrintWriter writer = response.getWriter();
        writer.write('\ufeff');
        writer.println("meetingId,title,meetingType,roomId,organizerId,startTime,endTime,expectNum,meetingStatus");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (Meeting m : rows) {
            writer.println(String.join(",",
                    String.valueOf(m.getMeetingId()),
                    csv(m.getTitle()),
                    csv(m.getMeetingType()),
                    String.valueOf(m.getRoomId()),
                    String.valueOf(m.getOrganizerId()),
                    m.getStartTime() == null ? "" : m.getStartTime().format(fmt),
                    m.getEndTime() == null ? "" : m.getEndTime().format(fmt),
                    String.valueOf(m.getExpectNum()),
                    csv(m.getMeetingStatus())));
        }
        writer.flush();
    }

    /** CSV 字段转义：含逗号、引号或换行时用双引号包裹，内部引号翻倍 */
    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    @Operation(summary = "预约冲突预检", description = "表单填写时实时校验会议室状态、时间先后与时段冲突；返回可预约或具体原因，不写库")
    @PostMapping("/check-conflict")
    public Result<String> checkConflict(@RequestParam Integer roomId,
                                        @RequestParam String startTime,
                                        @RequestParam String endTime,
                                        @RequestParam(required = false) Integer excludeId) {
        java.time.LocalDateTime start = java.time.LocalDateTime.parse(startTime.trim().replace(' ', 'T'));
        java.time.LocalDateTime end = java.time.LocalDateTime.parse(endTime.trim().replace(' ', 'T'));
        return Result.success(meetingService.checkConflict(roomId, start, end, excludeId));
    }

    @Operation(summary = "创建会议", description = "仅普通工作人员可发起预约（管理员为独立管理岗位，不参与预约）；@Valid 校验请求体后由服务端校验会议室状态、容量与时间冲突，状态固定为待审批")
    @PostMapping
    public Result<String> save(@Valid @RequestBody MeetingDTO dto) {
        return Result.success(meetingService.createMeeting(dto, CurrentUserContext.get()));
    }

    @Operation(summary = "编辑会议", description = "只有待审批的会议可以修改，且只能由会议发起人本人修改，管理员不代改预约内容")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @Valid @RequestBody MeetingDTO dto) {
        return Result.success(meetingService.updateMeeting(id, dto, CurrentUserContext.get()));
    }

    @Operation(summary = "审批通过", description = "管理员操作；同一事务更新状态、写审批记录与操作日志，触发器自动发通知")
    @PutMapping("/{id}/approve")
    public Result<String> approve(@PathVariable Integer id,
                                  @RequestParam(required = false) @Size(max = 200, message = "审批意见不能超过 200 个字符") String opinion) {
        return Result.success(meetingService.approveMeeting(id, "通过", opinion, CurrentUserContext.get()));
    }

    @Operation(summary = "审批驳回", description = "记录驳回意见，不发送会议通知")
    @PutMapping("/{id}/reject")
    public Result<String> reject(@PathVariable Integer id,
                                 @RequestParam(required = false) @Size(max = 200, message = "审批意见不能超过 200 个字符") String opinion) {
        return Result.success(meetingService.approveMeeting(id, "驳回", opinion, CurrentUserContext.get()));
    }

    @Operation(summary = "取消会议", description = "待审批或已通过的会议可以取消，取消后由触发器写入取消通知；已驳回、已结束、已取消不可取消")
    @PutMapping("/{id}/cancel")
    public Result<String> cancel(@PathVariable Integer id) {
        return Result.success(meetingService.cancelMeeting(id, CurrentUserContext.get()));
    }

    @Operation(summary = "结束会议", description = "只有已通过的会议可以结束，状态流转为已结束并写入状态变更日志")
    @PutMapping("/{id}/finish")
    public Result<String> finish(@PathVariable Integer id) {
        return Result.success(meetingService.finishMeeting(id, CurrentUserContext.get()));
    }

    @Operation(summary = "删除会议", description = "子表按外键级联删除，删除前触发器记录操作日志")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        meetingService.removeMeeting(id, CurrentUserContext.get());
        return Result.success("删除成功");
    }

    /** 普通工作人员只能查看本人发起或参与的会议，部门管理员只能查看本部门会议 */
    private void ensureVisible(Meeting m) {
        LoginUser user = CurrentUserContext.get();
        if (user != null && !dataScope.canSeeMeeting(user, m.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人发起或参与的会议，或本部门发起的会议");
        }
    }

    /** 当前用户是否能看到该会议：发起人或参会人 */
    private boolean visibleTo(Meeting m, LoginUser user) {
        return visibleTo(m.getOrganizerId(), m.getMeetingId(), user);
    }

    private boolean visibleTo(Integer organizerId, Integer meetingId, LoginUser user) {
        if (organizerId != null && organizerId.equals(user.getUserId())) {
            return true;
        }
        List<Integer> joined = meetingMapper.selectIdsByUser(user.getUserId());
        return joined != null && joined.contains(meetingId);
    }

    /** 动态 SQL 结果再按可见范围过滤一遍 */
    private List<Meeting> filterVisible(List<Meeting> list) {
        LoginUser user = CurrentUserContext.get();
        if (user == null || list == null) {
            return list;
        }
        Set<Integer> allowed = dataScope.visibleMeetingIds(user);
        if (allowed == null) {
            return list;
        }
        List<Meeting> res = new ArrayList<>();
        for (Meeting m : list) {
            if (allowed.contains(m.getMeetingId())) {
                res.add(m);
            }
        }
        return res;
    }
}
