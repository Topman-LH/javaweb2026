package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.dto.BatchParticipantDTO;
import com.gzu.meeting.dto.ParticipantDTO;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.mapper.ViewQueryMapper;
import com.gzu.meeting.service.MeetingParticipantService;
import com.gzu.meeting.vo.ParticipantDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 参会人员：会议发起人（或管理员）管理自己会议的参会名单——邀请、移除、调整出席状态。
 * 数据范围：普通工作人员只看到本人发起的会议下的参会人；被邀请人的“确认出席 / 现场签到”不在本模块处理，
 * 而是由本人在「我的消息」中收到的参会邀请消息里完成（对应 /messages/{id}/confirm、/messages/{id}/checkin）。
 */
@Tag(name = "参会人员", description = "参会邀请、出席确认与签到")
@RestController
@RequestMapping("/participants")
public class MeetingParticipantController {

    private static final List<String> ATTEND_STATUS = Arrays.asList("待确认", "已确认", "已拒绝");

    @Autowired
    private MeetingParticipantService participantService;

    @Autowired
    private ViewQueryMapper viewQueryMapper;

    @Autowired
    private DataScope dataScope;

    @Operation(summary = "参会明细（多表关联 VO）", description = "读取视图 v_participant_detail，返回会议标题、用户手机号、参会状态与签到情况；普通工作人员仅返回本人发起会议的参会记录")
    @GetMapping("/detail")
    public Result<List<ParticipantDetailVO>> detail(@RequestParam(required = false) Integer meetingId) {
        List<ParticipantDetailVO> rows = viewQueryMapper.selectParticipantDetail(meetingId);
        LoginUser user = CurrentUserContext.get();
        Set<Integer> managed = dataScope.managedMeetingIds(user);
        if (managed == null || rows == null) {
            return Result.success(rows);
        }
        Set<Integer> people = user.isDeptAdmin() ? dataScope.deptUserIds(user) : null;
        List<ParticipantDetailVO> result = new ArrayList<>();
        for (ParticipantDetailVO vo : rows) {
            if (managed.contains(vo.getMeetingId())
                    && (people == null || people.contains(vo.getUserId()))) {
                result.add(vo);
            }
        }
        return Result.success(result);
    }

    @Operation(summary = "参会列表", description = "可按会议、用户、出席状态筛选；普通工作人员仅返回本人发起会议的参会记录（我邀请的人）")
    @GetMapping
    public Result<List<MeetingParticipant>> list(@RequestParam(required = false) Integer meetingId,
                                                  @RequestParam(required = false) Integer userId,
                                                  @RequestParam(required = false) String status) {
        LambdaQueryWrapper<MeetingParticipant> wrapper = new LambdaQueryWrapper<MeetingParticipant>()
                .eq(meetingId != null, MeetingParticipant::getMeetingId, meetingId)
                .eq(userId != null, MeetingParticipant::getUserId, userId)
                .eq(StringUtils.hasText(status), MeetingParticipant::getAttendStatus, status)
                .orderByDesc(MeetingParticipant::getParticipantId);
        applyScope(wrapper);
        return Result.success(participantService.list(wrapper));
    }

    @Operation(summary = "参会分页", description = "按会议编号过滤，分页插件改写 SQL；普通工作人员仅返回本人发起会议的参会记录（我邀请的人）")
    @GetMapping("/page")
    public Result<IPage<MeetingParticipant>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "5") int pageSize,
                                                   @RequestParam(required = false) Integer meetingId) {
        Page<MeetingParticipant> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<MeetingParticipant> wrapper = new LambdaQueryWrapper<MeetingParticipant>()
                .eq(meetingId != null, MeetingParticipant::getMeetingId, meetingId)
                .orderByDesc(MeetingParticipant::getParticipantId);
        applyScope(wrapper);
        return Result.success(participantService.page(page, wrapper));
    }

    @Operation(summary = "参会详情", description = "普通工作人员只能查看本人发起会议的参会人")
    @GetMapping("/{id}")
    public Result<MeetingParticipant> getById(@PathVariable Integer id) {
        MeetingParticipant p = participantService.getById(id);
        if (p == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        Set<Integer> managed = dataScope.managedMeetingIds(user);
        if (managed != null && !managed.contains(p.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人发起或本部门会议的参会记录");
        }
        return Result.success(p);
    }

    @Operation(summary = "邀请参会", description = "校验会议与用户存在；被邀请人必须是普通工作人员（管理员为独立管理岗位不参与邀请，会议发起人本人也无需邀请），且不能重复邀请；出席状态固定为待确认；仅管理员或会议发起人可邀请")
    @PostMapping
    public Result<String> save(@Valid @RequestBody ParticipantDTO dto) {
        return Result.success(participantService.invite(dto, CurrentUserContext.get()));
    }

    @Operation(summary = "批量邀请参会", description = "一次为同一场会议选择多位普通工作人员；逐人校验存在性、角色、是否发起人本人与重复邀请，不符合条件的跳过；仅管理员或会议发起人可调用")
    @PostMapping("/batch")
    public Result<String> batchInvite(@Valid @RequestBody BatchParticipantDTO dto) {
        return Result.success(participantService.inviteBatch(dto, CurrentUserContext.get()));
    }

    @Operation(summary = "编辑参会记录", description = "仅管理员或会议发起人可调整出席状态，会议与用户不可更改，原签到时间保留")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingParticipant p) {
        MeetingParticipant old = participantService.getById(id);
        if (old == null) {
            return Result.error(404, "参会记录不存在");
        }
        LoginUser user = CurrentUserContext.get();
        Set<Integer> managed = dataScope.managedMeetingIds(user);
        if (managed != null && !managed.contains(old.getMeetingId())) {
            throw new BusinessException(403, "只能维护本人发起或本部门会议的参会记录");
        }
        String status = p.getAttendStatus();
        if (StringUtils.hasText(status)) {
            if (!ATTEND_STATUS.contains(status)) {
                throw new BusinessException(400, "出席状态只能为待确认、已确认或已拒绝");
            }
            old.setAttendStatus(status);
        }
        return participantService.updateById(old) ? Result.success("更新成功") : Result.error(500, "更新失败");
    }

    @Operation(summary = "现场签到", description = "写入签到流水，触发器自动把参会状态改为已确认并回填签到时间；重复签到返回 400；被邀请人通常通过「我的消息」中的 /messages/{id}/checkin 完成签到")
    @PutMapping("/{id}/checkin")
    public Result<String> checkin(@PathVariable Integer id) {
        return Result.success(participantService.checkin(id, CurrentUserContext.get()));
    }

    @Operation(summary = "删除参会记录", description = "仅管理员或会议发起人可移除参会人")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        MeetingParticipant old = participantService.getById(id);
        if (old == null) {
            return Result.error(404, "参会记录不存在");
        }
        LoginUser user = CurrentUserContext.get();
        Set<Integer> managed = dataScope.managedMeetingIds(user);
        if (managed != null && !managed.contains(old.getMeetingId())) {
            throw new BusinessException(403, "只能移除本人发起或本部门会议的参会人");
        }
        return participantService.removeById(id) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }

    /**
     * 数据范围：总管理员不限制；部门管理员只见本部门发起会议里的本部门参会人；
     * 普通工作人员只见本人发起会议下的参会人（我邀请的人）；别人邀请我的记录只在「我的消息」处理。
     */
    private void applyScope(LambdaQueryWrapper<MeetingParticipant> wrapper) {
        LoginUser user = CurrentUserContext.get();
        Set<Integer> managed = dataScope.managedMeetingIds(user);
        if (managed == null) {
            return;
        }
        if (managed.isEmpty()) {
            wrapper.eq(MeetingParticipant::getParticipantId, -1);
            return;
        }
        wrapper.in(MeetingParticipant::getMeetingId, managed);
        if (user.isDeptAdmin()) {
            Set<Integer> people = dataScope.deptUserIds(user);
            if (people.isEmpty()) {
                wrapper.eq(MeetingParticipant::getParticipantId, -1);
            } else {
                wrapper.in(MeetingParticipant::getUserId, people);
            }
        }
    }
}
