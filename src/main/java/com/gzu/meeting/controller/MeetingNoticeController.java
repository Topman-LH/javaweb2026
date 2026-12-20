package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingNotice;
import com.gzu.meeting.service.MeetingNoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 会议通知查询与维护。普通工作人员只读，且只能查看本人发起或参与会议的通知。
 */
@Tag(name = "会议通知", description = "会议通知发布与查询")
@RestController
@RequestMapping("/notices")
public class MeetingNoticeController {

    @Autowired
    private MeetingNoticeService noticeService;

    @Autowired
    private DataScope dataScope;

    @Operation(summary = "列表查询", description = "可按会议编号 filterId 过滤；普通工作人员仅返回本人发起或参与会议的通知")
    @GetMapping
    public Result<List<MeetingNotice>> list(@RequestParam(required = false) Integer filterId) {
        LambdaQueryWrapper<MeetingNotice> wrapper = new LambdaQueryWrapper<MeetingNotice>()
                .eq(filterId != null, MeetingNotice::getMeetingId, filterId)
                .orderByDesc(MeetingNotice::getSendTime);
        if (!applyVisibleScope(wrapper)) {
            return Result.success(new ArrayList<>());
        }
        return Result.success(noticeService.list(wrapper));
    }

    @Operation(summary = "分页查询", description = "普通工作人员仅返回本人发起或参与会议的通知")
    @GetMapping("/page")
    public Result<IPage<MeetingNotice>> page(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "5") int pageSize,
                                        @RequestParam(required = false) Integer filterId) {
        Page<MeetingNotice> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<MeetingNotice> wrapper = new LambdaQueryWrapper<MeetingNotice>()
                .eq(filterId != null, MeetingNotice::getMeetingId, filterId)
                .orderByDesc(MeetingNotice::getSendTime);
        if (!applyVisibleScope(wrapper)) {
            return Result.success(page);
        }
        return Result.success(noticeService.page(page, wrapper));
    }

    @Operation(summary = "详情查询", description = "普通工作人员只能查看本人发起或参与会议的通知")
    @GetMapping("/{id}")
    public Result<MeetingNotice> getById(@PathVariable Integer id) {
        MeetingNotice notice = noticeService.getById(id);
        if (notice == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, notice.getMeetingId())) {
            throw new BusinessException(403, "只能查看本人发起或参与会议的通知");
        }
        return Result.success(notice);
    }

    @Operation(summary = "新增记录", description = "仅管理员")
    @PostMapping
    public Result<String> save(@RequestBody MeetingNotice entity) {
        return noticeService.save(entity)
                ? Result.success("新增成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录", description = "仅管理员")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingNotice entity) {
        entity.setNoticeId(id);
        return noticeService.updateById(entity)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录", description = "仅管理员")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return noticeService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }

    /** 管理员不限制返回 true；普通工作人员追加可见会议过滤，无任何可见会议时返回 false（结果为空） */
    private boolean applyVisibleScope(LambdaQueryWrapper<MeetingNotice> wrapper) {
        LoginUser user = CurrentUserContext.get();
        if (dataScope.visibleMeetingIds(user) == null) {
            return true;
        }
        Set<Integer> ids = dataScope.visibleMeetingIds(user);
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        wrapper.in(MeetingNotice::getMeetingId, ids);
        return true;
    }
}
