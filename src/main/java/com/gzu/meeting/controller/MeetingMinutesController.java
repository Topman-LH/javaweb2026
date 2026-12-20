package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingMinutes;
import com.gzu.meeting.service.MeetingMinutesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 会议纪要：管理员维护，普通工作人员只读且只能查看本人发起或参与会议的纪要。
 */
@Tag(name = "会议纪要", description = "会议纪要归档与维护")
@RestController
@RequestMapping("/minutes")
public class MeetingMinutesController {

    @Autowired private MeetingMinutesService svc;

    @Autowired private DataScope dataScope;

    @Operation(summary = "列表查询", description = "可按会议编号过滤；普通工作人员仅返回本人发起或参与会议的纪要")
    @GetMapping
    public Result<List<MeetingMinutes>> list(@RequestParam(required = false) Integer meetingId) {
        LambdaQueryWrapper<MeetingMinutes> w = new LambdaQueryWrapper<MeetingMinutes>()
                .eq(meetingId != null, MeetingMinutes::getMeetingId, meetingId)
                .orderByDesc(MeetingMinutes::getSubmitTime);
        if (!applyVisibleScope(w)) {
            return Result.success(new ArrayList<>());
        }
        return Result.success(svc.list(w));
    }

    @Operation(summary = "分页查询", description = "普通工作人员仅返回本人发起或参与会议的纪要")
    @GetMapping("/page")
    public Result<IPage<MeetingMinutes>> page(@RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(defaultValue = "5") int pageSize) {
        Page<MeetingMinutes> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<MeetingMinutes> w = new LambdaQueryWrapper<MeetingMinutes>()
                .orderByDesc(MeetingMinutes::getSubmitTime);
        if (!applyVisibleScope(w)) {
            return Result.success(page);
        }
        return Result.success(svc.page(page, w));
    }

    @Operation(summary = "详情查询", description = "普通工作人员只能查看本人发起或参与会议的纪要")
    @GetMapping("/{id}")
    public Result<MeetingMinutes> getById(@PathVariable Integer id) {
        MeetingMinutes minutes = svc.getById(id);
        if (minutes == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, minutes.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人发起或参与会议的纪要");
        }
        if (user != null && user.isDeptAdmin()
                && !dataScope.deptUserIds(user).contains(minutes.getRecorderId())) {
            throw new BusinessException(403, "部门管理员只能查看本部门人员撰写的纪要");
        }
        return Result.success(minutes);
    }

    @Operation(summary = "新增记录", description = "仅管理员")
    @PostMapping
    public Result<String> save(@RequestBody MeetingMinutes entity) {
        return svc.save(entity) ? Result.success("新增成功") : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录", description = "仅管理员")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingMinutes entity) {
        entity.setMinutesId(id);
        return svc.updateById(entity) ? Result.success("更新成功") : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录", description = "仅管理员")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return svc.removeById(id) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }

    /** 管理员不限制返回 true；普通工作人员追加可见会议过滤，无任何可见会议时返回 false（结果为空） */
    private boolean applyVisibleScope(LambdaQueryWrapper<MeetingMinutes> w) {
        LoginUser user = CurrentUserContext.get();
        if (dataScope.visibleMeetingIds(user) == null) {
            return true;
        }
        Set<Integer> ids = dataScope.visibleMeetingIds(user);
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        w.in(MeetingMinutes::getMeetingId, ids);
        if (user != null && user.isDeptAdmin()) {
            Set<Integer> people = dataScope.deptUserIds(user);
            if (people.isEmpty()) {
                return false;
            }
            w.in(MeetingMinutes::getRecorderId, people);
        }
        return true;
    }
}
