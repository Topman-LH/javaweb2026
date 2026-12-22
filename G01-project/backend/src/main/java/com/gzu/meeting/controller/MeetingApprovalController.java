package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingApproval;
import com.gzu.meeting.mapper.ViewQueryMapper;
import com.gzu.meeting.service.MeetingApprovalService;
import com.gzu.meeting.vo.ApprovalDetailVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 审批记录 接口。 */
@Tag(name = "审批记录", description = "会议审批流转记录查询")
@RestController
@RequestMapping("/approvals")
public class MeetingApprovalController {

    @Autowired private MeetingApprovalService svc;
    @Autowired private ViewQueryMapper viewQueryMapper;
    @Autowired private DataScope dataScope;

    @Operation(summary = "审批明细（多表关联 VO）", description = "读取视图 v_approval_detail，返回会议标题与审批人姓名，可按会议编号过滤")
    @GetMapping("/detail")
    public Result<List<ApprovalDetailVO>> detail(@RequestParam(required = false) Integer meetingId) {
        List<ApprovalDetailVO> rows = viewQueryMapper.selectApprovalDetail(meetingId);
        Set<Integer> visible = visibleMeetings();
        if (visible == null || rows == null) {
            return Result.success(rows);
        }
        List<ApprovalDetailVO> result = new ArrayList<>();
        for (ApprovalDetailVO vo : rows) {
            if (visible.contains(vo.getMeetingId())) {
                result.add(vo);
            }
        }
        return Result.success(result);
    }

    @Operation(summary = "列表查询")
    @GetMapping
    public Result<List<MeetingApproval>> list(@RequestParam(required = false) Integer filterId) {
        LambdaQueryWrapper<MeetingApproval> w = new LambdaQueryWrapper<MeetingApproval>()
                .eq(filterId != null, MeetingApproval::getMeetingId, filterId)
                .orderByDesc(MeetingApproval::getApproveTime);
        applyScope(w);
        return Result.success(svc.list(w));
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public Result<IPage<MeetingApproval>> page(@RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "8") int pageSize) {
        LambdaQueryWrapper<MeetingApproval> w = new LambdaQueryWrapper<>();
        applyScope(w);
        return Result.success(svc.page(new Page<>(pageNum, pageSize), w));
    }

    private Set<Integer> visibleMeetings() {
        LoginUser user = CurrentUserContext.get();
        return dataScope.visibleMeetingIds(user);
    }

    private void applyScope(LambdaQueryWrapper<MeetingApproval> wrapper) {
        Set<Integer> visible = visibleMeetings();
        if (visible == null) {
            return;
        }
        if (visible.isEmpty()) {
            wrapper.eq(MeetingApproval::getApprovalId, -1);
        } else {
            wrapper.in(MeetingApproval::getMeetingId, visible);
        }
    }

    @Operation(summary = "详情查询", description = "按当前用户数据范围校验，不能越权读取其它部门或其它人会议的审批记录")
    @GetMapping("/{id}")
    public Result<MeetingApproval> getById(@PathVariable Integer id) {
        MeetingApproval record = svc.getById(id);
        if (record == null) {
            throw new BusinessException(404, "审批记录不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, record.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人或本部门相关会议的审批记录");
        }
        return Result.success(record);
    }

    private void requireAdmin() {
        LoginUser user = CurrentUserContext.get();
        if (user == null || !user.isAdmin()) {
            throw new BusinessException(403, "审批记录由系统自动生成，仅总管理员可维护");
        }
    }

    @Operation(summary = "新增记录", description = "仅总管理员可操作，审批记录由系统自动生成")
    @PostMapping
    public Result<String> save(@RequestBody MeetingApproval entity) {
        requireAdmin();
        return svc.save(entity) ? Result.success("新增成功") : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录", description = "仅总管理员可操作，审批记录由系统自动生成")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingApproval entity) {
        requireAdmin();
        entity.setApprovalId(id);
        return svc.updateById(entity) ? Result.success("更新成功") : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录", description = "仅总管理员可操作，审批记录由系统自动生成")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        requireAdmin();
        return svc.removeById(id) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }
}
