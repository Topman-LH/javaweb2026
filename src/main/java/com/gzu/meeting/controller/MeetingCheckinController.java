package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingCheckin;
import com.gzu.meeting.service.MeetingCheckinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * 签到记录接口。签到流水由“参会人员-签到”接口写入，普通工作人员为只读；
 * 普通工作人员只看到本人的签到记录与本人发起会议下的签到记录。
 */
@Tag(name = "签到记录", description = "参会签到流水查询")
@RestController
@RequestMapping("/checkins")
public class MeetingCheckinController {

    @Autowired private MeetingCheckinService svc;

    @Autowired private DataScope dataScope;

    @Operation(summary = "列表查询", description = "普通工作人员仅返回本人或本人发起会议的签到记录")
    @GetMapping
    public Result<List<MeetingCheckin>> list(@RequestParam(required = false) Integer filterId) {
        LambdaQueryWrapper<MeetingCheckin> w = new LambdaQueryWrapper<MeetingCheckin>()
                .eq(filterId != null, MeetingCheckin::getMeetingId, filterId)
                .orderByDesc(MeetingCheckin::getCheckinTime);
        applyScope(w);
        return Result.success(svc.list(w));
    }

    @Operation(summary = "分页查询", description = "普通工作人员仅返回本人或本人发起会议的签到记录")
    @GetMapping("/page")
    public Result<IPage<MeetingCheckin>> page(@RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "8") int pageSize) {
        Page<MeetingCheckin> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<MeetingCheckin> w = new LambdaQueryWrapper<MeetingCheckin>()
                .orderByDesc(MeetingCheckin::getCheckinTime);
        applyScope(w);
        return Result.success(svc.page(page, w));
    }

    @Operation(summary = "详情查询", description = "普通工作人员只能查看本人或本人发起会议的签到记录")
    @GetMapping("/{id}")
    public Result<MeetingCheckin> getById(@PathVariable Integer id) {
        MeetingCheckin record = svc.getById(id);
        if (record == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, record.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人或本部门相关会议的签到记录");
        }
        if (user != null && user.isDeptAdmin()) {
            Set<Integer> people = dataScope.deptUserIds(user);
            if (!people.contains(record.getUserId())) {
                throw new BusinessException(403, "部门管理员只能查看本部门人员的签到记录");
            }
        }
        return Result.success(record);
    }

    @Operation(summary = "新增记录", description = "仅管理员，签到由参会人员签到接口写入")
    @PostMapping
    public Result<String> save(@RequestBody MeetingCheckin entity) {
        return svc.save(entity) ? Result.success("新增成功") : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录", description = "仅管理员")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingCheckin entity) {
        entity.setCheckinId(id);
        return svc.updateById(entity) ? Result.success("更新成功") : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录", description = "仅管理员")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return svc.removeById(id) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }

    /**
     * 数据范围：总管理员不限制；部门管理员只见本部门成员发起会议且签到人为本部门成员的流水；
     * 普通工作人员只见本人发起会议的签到流水（本人被邀请会议的签到在消息铃铛中查看）。
     */
    private void applyScope(LambdaQueryWrapper<MeetingCheckin> w) {
        LoginUser user = CurrentUserContext.get();
        Set<Integer> visible = dataScope.visibleMeetingIds(user);
        if (visible == null) {
            return;
        }
        if (visible.isEmpty()) {
            w.eq(MeetingCheckin::getCheckinId, -1);
            return;
        }
        w.in(MeetingCheckin::getMeetingId, visible);
        if (user.isDeptAdmin()) {
            Set<Integer> people = dataScope.deptUserIds(user);
            if (people.isEmpty()) {
                w.eq(MeetingCheckin::getCheckinId, -1);
            } else {
                w.in(MeetingCheckin::getUserId, people);
            }
        }
    }
}
