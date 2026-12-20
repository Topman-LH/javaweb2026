package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.dto.FeedbackDTO;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingFeedback;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.service.MeetingFeedbackService;
import com.gzu.meeting.service.MeetingParticipantService;
import com.gzu.meeting.service.MeetingService;
import com.gzu.meeting.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 会议反馈：评分 1-5，同一用户对同一场会议只能反馈一次。
 * 反馈只能由普通工作人员本人提交、修改与删除，且只能对本人发起或参与、已通过/已结束的会议提交；
 * 管理员为独立管理岗位，不参与反馈评分，只可查看全部反馈。
 * 普通工作人员查询时可看到本人提交的反馈与本人发起会议收到的反馈。
 */
@Tag(name = "会议反馈", description = "参会反馈与评分")
@RestController
@RequestMapping("/feedbacks")
public class MeetingFeedbackController {

    @Autowired
    private MeetingFeedbackService feedbackService;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private UserService userService;

    @Autowired
    private MeetingParticipantService participantService;

    @Autowired
    private DataScope dataScope;

    @Operation(summary = "反馈列表", description = "普通工作人员只返回本人提交的反馈与本人发起会议收到的反馈")
    @GetMapping
    public Result<List<MeetingFeedback>> list() {
        return Result.success(feedbackService.list(scopedWrapper()));
    }

    @Operation(summary = "反馈分页", description = "普通工作人员只返回本人提交的反馈与本人发起会议收到的反馈")
    @GetMapping("/page")
    public Result<IPage<MeetingFeedback>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "5") int pageSize) {
        Page<MeetingFeedback> page = new Page<>(pageNum, pageSize);
        return Result.success(feedbackService.page(page, scopedWrapper()));
    }

    @Operation(summary = "反馈详情", description = "普通工作人员只能查看本人的反馈或本人发起会议的反馈")
    @GetMapping("/{id}")
    public Result<MeetingFeedback> getById(@PathVariable Integer id) {
        MeetingFeedback old = feedbackService.getById(id);
        if (old == null) {
            return Result.success(null);
        }
        LoginUser user = CurrentUserContext.get();
        if (!dataScope.canSeeMeeting(user, old.getMeetingId())
                && !(dataScope.isNormalUser(user) && user.getUserId().equals(old.getUserId()))) {
            throw new BusinessException(403, "只能查看本人或本部门相关会议的反馈");
        }
        if (user != null && user.isDeptAdmin()
                && !dataScope.deptUserIds(user).contains(old.getUserId())) {
            throw new BusinessException(403, "部门管理员只能查看本部门人员提交的反馈");
        }
        return Result.success(old);
    }

    @Operation(summary = "提交反馈",
            description = "@Valid 校验评分 1-5；仅普通工作人员本人可提交（管理员为独立管理岗位不参与评分），且只能对本人发起或参与、已通过/已结束的会议提交，重复反馈返回 400")
    @PostMapping
    public Result<String> save(@Valid @RequestBody FeedbackDTO dto) {
        LoginUser user = CurrentUserContext.get();
        if (user == null || !"普通工作人员".equals(user.getUserRole())) {
            throw new BusinessException(403, "会议反馈仅限普通工作人员本人提交，管理员不参与评分");
        }
        if (!user.getUserId().equals(dto.getUserId())) {
            throw new BusinessException(403, "反馈只能以本人身份提交");
        }
        Meeting meeting = meetingService.getById(dto.getMeetingId());
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (userService.getById(dto.getUserId()) == null) {
            throw new BusinessException(404, "用户不存在");
        }
        boolean organizer = user.getUserId().equals(meeting.getOrganizerId());
        long joined = participantService.count(new LambdaQueryWrapper<MeetingParticipant>()
                .eq(MeetingParticipant::getMeetingId, dto.getMeetingId())
                .eq(MeetingParticipant::getUserId, user.getUserId()));
        if (!organizer && joined == 0) {
            throw new BusinessException(403, "只能对本人发起或参与的会议提交反馈");
        }
        if (!"已通过".equals(meeting.getMeetingStatus()) && !"已结束".equals(meeting.getMeetingStatus())) {
            throw new BusinessException(400, "会议通过后才能提交反馈");
        }
        MeetingFeedback entity = new MeetingFeedback();
        entity.setMeetingId(dto.getMeetingId());
        entity.setUserId(dto.getUserId());
        entity.setRating(dto.getRating());
        entity.setComment(dto.getComment());
        entity.setFeedbackTime(LocalDateTime.now());
        return feedbackService.save(entity)
                ? Result.success("反馈提交成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "编辑反馈", description = "仅反馈提交人本人可修改评分与意见，会议与反馈人不可更改")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingFeedback entity) {
        MeetingFeedback old = feedbackService.getById(id);
        if (old == null) {
            throw new BusinessException(404, "反馈不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (user == null || !user.getUserId().equals(old.getUserId())) {
            throw new BusinessException(403, "只能修改本人的反馈");
        }
        entity.setFeedbackId(id);
        entity.setMeetingId(old.getMeetingId());
        entity.setUserId(old.getUserId());
        entity.setFeedbackTime(old.getFeedbackTime());
        return feedbackService.updateById(entity)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除反馈", description = "仅反馈提交人本人可删除；管理员只读全部反馈，不代删")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        MeetingFeedback old = feedbackService.getById(id);
        if (old == null) {
            throw new BusinessException(404, "反馈不存在");
        }
        LoginUser user = CurrentUserContext.get();
        if (user == null || !user.getUserId().equals(old.getUserId())) {
            throw new BusinessException(403, "只能删除本人的反馈");
        }
        return feedbackService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }

    /** 普通工作人员可查询本人提交的反馈 + 本人发起会议收到的反馈，管理员不限制 */
    private LambdaQueryWrapper<MeetingFeedback> scopedWrapper() {
        LambdaQueryWrapper<MeetingFeedback> wrapper = new LambdaQueryWrapper<MeetingFeedback>()
                .orderByDesc(MeetingFeedback::getFeedbackTime);
        LoginUser user = CurrentUserContext.get();
        if (dataScope.isNormalUser(user)) {
            Set<Integer> organized = dataScope.organizedMeetingIds(user);
            wrapper.and(w -> w.eq(MeetingFeedback::getUserId, user.getUserId())
                    .or(!organized.isEmpty(), x -> x.in(MeetingFeedback::getMeetingId, organized)));
        } else if (user != null && user.isDeptAdmin()) {
            Set<Integer> deptMeetings = dataScope.deptMeetingIds(user);
            Set<Integer> deptPeople = dataScope.deptUserIds(user);
            if (deptMeetings.isEmpty() || deptPeople.isEmpty()) {
                wrapper.eq(MeetingFeedback::getFeedbackId, -1);
            } else {
                wrapper.in(MeetingFeedback::getMeetingId, deptMeetings)
                        .in(MeetingFeedback::getUserId, deptPeople);
            }
        }
        return wrapper;
    }
}
