package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.entity.UserMessage;
import com.gzu.meeting.service.MeetingParticipantService;
import com.gzu.meeting.service.MeetingService;
import com.gzu.meeting.service.UserMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 我的消息：普通工作人员个人的站内通知（参会邀请、审批结果、会议变更等），入口是顶栏铃铛。
 * 被邀请人收到「参会邀请」消息后，直接在该消息中确认出席或现场签到，无需进入「参会人员」。
 * 管理员是平台管理岗位，不参会也不被邀请，不产生也不接收会议消息。
 */
@Tag(name = "我的消息", description = "普通工作人员个人消息列表、未读数、已读标记与参会邀请处理")
@RestController
@RequestMapping("/messages")
public class UserMessageController {

    @Autowired
    private UserMessageService messageService;

    @Autowired
    private MeetingParticipantService participantService;

    @Autowired
    private MeetingService meetingService;

    @Operation(summary = "我的消息列表", description = "按时间倒序返回当前用户的消息，unreadOnly=true 只返回未读；参会邀请消息附带本人参会状态与会议状态")
    @GetMapping
    public Result<List<UserMessage>> list(@RequestParam(required = false) Boolean unreadOnly) {
        Integer uid = currentUserId();
        LambdaQueryWrapper<UserMessage> wrapper = new LambdaQueryWrapper<UserMessage>()
                .eq(UserMessage::getUserId, uid)
                .eq(Boolean.TRUE.equals(unreadOnly), UserMessage::getIsRead, 0)
                .orderByDesc(UserMessage::getCreateTime)
                .orderByDesc(UserMessage::getMessageId);
        List<UserMessage> list = messageService.list(wrapper);
        list.forEach(this::fillInviteInfo);
        return Result.success(list);
    }

    @Operation(summary = "未读消息数", description = "返回当前用户未读消息数量，用于顶栏消息角标")
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.success(messageService.unreadCount(currentUserId()));
    }

    @Operation(summary = "标记单条已读", description = "只能标记本人的消息")
    @PutMapping("/{id}/read")
    public Result<String> read(@PathVariable Integer id) {
        UserMessage msg = requireOwnMessage(id);
        markRead(msg);
        return Result.success("已标为已读");
    }

    @Operation(summary = "全部标为已读", description = "将当前用户的全部未读消息标为已读")
    @PutMapping("/read-all")
    public Result<String> readAll() {
        int n = messageService.markAllRead(currentUserId());
        return Result.success("已将 " + n + " 条消息标为已读");
    }

    @Operation(summary = "在消息中确认出席", description = "仅本人收到的参会邀请消息可操作，确认后参会状态变为已确认并自动标为已读")
    @PutMapping("/{id}/confirm")
    public Result<String> confirm(@PathVariable Integer id) {
        UserMessage msg = requireOwnMessage(id);
        if (!"参会邀请".equals(msg.getMessageType())) {
            throw new BusinessException(400, "只有参会邀请消息可以确认出席");
        }
        MeetingParticipant p = findInviteRecord(msg);
        if (p == null) {
            throw new BusinessException(404, "参会记录不存在或已被移除");
        }
        String result = participantService.confirm(p.getParticipantId(), CurrentUserContext.get());
        markRead(msg);
        return Result.success(result);
    }

    @Operation(summary = "在消息中现场签到", description = "仅本人收到的参会邀请消息可操作，写入签到流水并自动回填参会状态与签到时间")
    @PutMapping("/{id}/checkin")
    public Result<String> checkin(@PathVariable Integer id) {
        UserMessage msg = requireOwnMessage(id);
        if (!"参会邀请".equals(msg.getMessageType())) {
            throw new BusinessException(400, "只有参会邀请消息可以现场签到");
        }
        MeetingParticipant p = findInviteRecord(msg);
        if (p == null) {
            throw new BusinessException(404, "参会记录不存在或已被移除");
        }
        String result = participantService.checkin(p.getParticipantId(), CurrentUserContext.get());
        markRead(msg);
        return Result.success(result);
    }

    @Operation(summary = "删除消息", description = "只能删除本人的消息")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        UserMessage msg = requireOwnMessage(id);
        return messageService.removeById(msg.getMessageId()) ? Result.success("删除成功") : Result.error(500, "删除失败");
    }

    /** 参会邀请消息补充本人参会记录与会议状态，供前端在消息卡片上直接展示状态与操作按钮 */
    private void fillInviteInfo(UserMessage msg) {
        if (msg == null || !"参会邀请".equals(msg.getMessageType()) || msg.getMeetingId() == null) {
            return;
        }
        Meeting meeting = meetingService.getById(msg.getMeetingId());
        if (meeting != null) {
            msg.setMeetingStatus(meeting.getMeetingStatus());
            msg.setMeetingTitle(meeting.getTitle());
        }
        MeetingParticipant p = findInviteRecord(msg);
        if (p != null) {
            msg.setParticipantId(p.getParticipantId());
            msg.setAttendStatus(p.getAttendStatus());
            msg.setCheckinTime(p.getCheckinTime());
        }
    }

    /** 参会邀请消息对应的参会记录：同一会议、同一接收人 */
    private MeetingParticipant findInviteRecord(UserMessage msg) {
        if (msg == null || msg.getMeetingId() == null || msg.getUserId() == null) {
            return null;
        }
        List<MeetingParticipant> rows = participantService.list(new LambdaQueryWrapper<MeetingParticipant>()
                .eq(MeetingParticipant::getMeetingId, msg.getMeetingId())
                .eq(MeetingParticipant::getUserId, msg.getUserId())
                .orderByDesc(MeetingParticipant::getParticipantId));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private UserMessage requireOwnMessage(Integer id) {
        UserMessage msg = messageService.getById(id);
        if (msg == null) {
            throw new BusinessException(404, "消息不存在");
        }
        if (!currentUserId().equals(msg.getUserId())) {
            throw new BusinessException(403, "只能操作本人的消息");
        }
        return msg;
    }

    private void markRead(UserMessage msg) {
        if (!Integer.valueOf(1).equals(msg.getIsRead())) {
            msg.setIsRead(1);
            messageService.updateById(msg);
        }
    }

    private Integer currentUserId() {
        LoginUser user = CurrentUserContext.get();
        if (user == null || user.getUserId() == null) {
            throw new BusinessException(401, "请先登录");
        }
        // 管理员是平台管理岗位，不发起预约、不被邀请参会，因此也不接收会议消息
        if ("管理员".equals(user.getUserRole())) {
            throw new BusinessException(403, "管理员为平台管理岗位，不接收会议消息");
        }
        return user.getUserId();
    }
}
