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
import com.gzu.meeting.entity.MeetingResourceUse;
import com.gzu.meeting.service.MeetingResourceUseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/** MeetingResourceUse 基础 CRUD。普通工作人员可查看本人相关会议的领用记录，并为本人的会议登记、修改、删除。 */
@Tag(name = "资源使用", description = "会议占用资源登记")
@RestController
@RequestMapping("/resource-uses")
public class MeetingResourceUseController {

    @Autowired private MeetingResourceUseService svc;

    @Autowired private DataScope dataScope;

    @Operation(summary = "列表查询")
    @GetMapping
    public Result<List<MeetingResourceUse>> list(@RequestParam(required = false) Integer meetingId) {
        LambdaQueryWrapper<MeetingResourceUse> w = new LambdaQueryWrapper<MeetingResourceUse>()
                .eq(meetingId != null, MeetingResourceUse::getMeetingId, meetingId);
        applyScope(w);
        return Result.success(svc.list(w));
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public Result<IPage<MeetingResourceUse>> page(@RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(defaultValue = "5") int pageSize) {
        LambdaQueryWrapper<MeetingResourceUse> w = new LambdaQueryWrapper<MeetingResourceUse>();
        applyScope(w);
        return Result.success(svc.page(new Page<>(pageNum, pageSize), w));
    }

    @Operation(summary = "详情查询")
    @GetMapping("/{id}")
    public Result<MeetingResourceUse> getById(@PathVariable Integer id) {
        MeetingResourceUse use = svc.getById(id);
        if (use == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, use.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人相关会议的领用记录");
        }
        return Result.success(use);
    }

    @Operation(summary = "新增记录")
    @PostMapping
    public Result<String> save(@RequestBody MeetingResourceUse entity) {
        checkFields(entity);
        LoginUser user = CurrentUserContext.get();
        if (dataScope.isNormalUser(user) && !dataScope.organizedMeetingIds(user).contains(entity.getMeetingId())) {
            throw new BusinessException(403, "只能为本人发起的会议登记资源使用");
        }
        return svc.save(entity) ? Result.success("新增成功") : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingResourceUse entity) {
        MeetingResourceUse old = svc.getById(id);
        if (old == null) {
            return Result.error(404, "记录不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (dataScope.isNormalUser(user)) {
            Set<Integer> organized = dataScope.organizedMeetingIds(user);
            if (!organized.contains(old.getMeetingId())
                    || (entity.getMeetingId() != null && !organized.contains(entity.getMeetingId()))) {
                throw new BusinessException(403, "只能修改本人发起会议的资源使用记录");
            }
        }
        entity.setUseId(id);
        if (entity.getMeetingId() == null) {
            entity.setMeetingId(old.getMeetingId());
        }
        if (entity.getResourceId() == null) {
            entity.setResourceId(old.getResourceId());
        }
        if (entity.getUseNum() == null) {
            entity.setUseNum(old.getUseNum());
        }
        checkFields(entity);
        return svc.updateById(entity) ? Result.success("更新成功") : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        MeetingResourceUse old = svc.getById(id);
        if (old == null) {
            return Result.error(404, "记录不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (dataScope.isNormalUser(user) && !dataScope.organizedMeetingIds(user).contains(old.getMeetingId())) {
            throw new BusinessException(403, "只能删除本人发起会议的资源使用记录");
        }
        return svc.removeById(id) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }

    private void checkFields(MeetingResourceUse entity) {
        if (entity.getMeetingId() == null || entity.getResourceId() == null) {
            throw new BusinessException(400, "会议与资源不能为空");
        }
        if (entity.getUseNum() == null || entity.getUseNum() <= 0) {
            throw new BusinessException(400, "使用数量必须大于 0");
        }
    }

    /** 普通工作人员只能看到本人发起或参与的会议下的资源领用记录 */
    private void applyScope(LambdaQueryWrapper<MeetingResourceUse> wrapper) {
        LoginUser user = CurrentUserContext.get();
        Set<Integer> visible = dataScope.visibleMeetingIds(user);
        if (visible == null) {
            return;
        }
        if (visible == null || visible.isEmpty()) {
            wrapper.eq(MeetingResourceUse::getUseId, -1);
            return;
        }
        wrapper.in(MeetingResourceUse::getMeetingId, visible);
    }
}
