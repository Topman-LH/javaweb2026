package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.dto.BatchParticipantDTO;
import com.gzu.meeting.dto.ParticipantDTO;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingCheckin;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.entity.MeetingRoom;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.mapper.MeetingParticipantMapper;
import com.gzu.meeting.service.MeetingCheckinService;
import com.gzu.meeting.service.MeetingParticipantService;
import com.gzu.meeting.service.MeetingRoomService;
import com.gzu.meeting.service.MeetingService;
import com.gzu.meeting.service.UserMessageService;
import com.gzu.meeting.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 参会业务实现：邀请校验重复，签到写流水表并由触发器联动参会状态。
 */
@Service
public class MeetingParticipantServiceImpl extends ServiceImpl<MeetingParticipantMapper, MeetingParticipant>
        implements MeetingParticipantService {

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private UserService userService;

    @Autowired
    private MeetingCheckinService checkinService;

    @Autowired
    private MeetingRoomService roomService;

    @Autowired
    private UserMessageService messageService;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String invite(ParticipantDTO dto, LoginUser user) {
        Meeting meeting = checkInvitePermission(dto.getMeetingId(), user);
        User invitee = userService.getById(dto.getUserId());
        if (invitee == null) {
            throw new BusinessException(404, "被邀请的用户不存在");
        }
        if ("管理员".equals(invitee.getUserRole())) {
            throw new BusinessException(400, "管理员为独立管理岗位，不能被邀请为参会人员");
        }
        if (invitee.getUserId().equals(meeting.getOrganizerId())) {
            throw new BusinessException(400, "会议发起人本人无需邀请");
        }
        long exists = count(new LambdaQueryWrapper<MeetingParticipant>()
                .eq(MeetingParticipant::getMeetingId, dto.getMeetingId())
                .eq(MeetingParticipant::getUserId, dto.getUserId()));
        if (exists > 0) {
            throw new BusinessException(400, "该用户已在参会名单中");
        }
        MeetingParticipant p = new MeetingParticipant();
        p.setMeetingId(dto.getMeetingId());
        p.setUserId(dto.getUserId());
        p.setAttendStatus("待确认");
        save(p);
        sendInviteMessage(meeting, dto.getUserId());
        return "邀请已发送";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String inviteBatch(BatchParticipantDTO dto, LoginUser user) {
        Meeting meeting = checkInvitePermission(dto.getMeetingId(), user);
        Set<Integer> ids = new LinkedHashSet<>(dto.getUserIds());
        int invited = 0;
        int skipped = 0;
        for (Integer userId : ids) {
            if (userId == null) {
                skipped++;
                continue;
            }
            User invitee = userService.getById(userId);
            if (invitee == null || "管理员".equals(invitee.getUserRole())
                    || userId.equals(meeting.getOrganizerId())) {
                skipped++;
                continue;
            }
            long exists = count(new LambdaQueryWrapper<MeetingParticipant>()
                    .eq(MeetingParticipant::getMeetingId, dto.getMeetingId())
                    .eq(MeetingParticipant::getUserId, userId));
            if (exists > 0) {
                skipped++;
                continue;
            }
            MeetingParticipant p = new MeetingParticipant();
            p.setMeetingId(dto.getMeetingId());
            p.setUserId(userId);
            p.setAttendStatus("待确认");
            save(p);
            sendInviteMessage(meeting, userId);
            invited++;
        }
        if (invited == 0) {
            throw new BusinessException(400, skipped > 0
                    ? "所选用户均不可邀请（已在名单中、为管理员或发起人本人、或不存在）"
                    : "请至少选择一位用户");
        }
        return "成功邀请 " + invited + " 人" + (skipped > 0
                ? "，跳过 " + skipped + " 人（已在名单中、为管理员或发起人本人、或不存在）" : "");
    }

    /** 邀请前统一校验会议状态与操作权限，单人邀请与批量邀请共用 */
    private Meeting checkInvitePermission(Integer meetingId, LoginUser user) {
        Meeting meeting = meetingService.getById(meetingId);
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (user != null && !user.isMeetingAdmin() && !user.getUserId().equals(meeting.getOrganizerId())) {
            throw new BusinessException(403, "只有管理员或会议发起人可以邀请参会人");
        }
        if ("已取消".equals(meeting.getMeetingStatus()) || "已驳回".equals(meeting.getMeetingStatus())
                || "已结束".equals(meeting.getMeetingStatus())) {
            throw new BusinessException(400, "该会议当前状态不能邀请参会人");
        }
        return meeting;
    }

    /** 写入参会记录后给被邀请人发送一条站内消息，落在其「我的消息」里并计入未读角标 */
    private void sendInviteMessage(Meeting meeting, Integer inviteeId) {
        MeetingRoom room = meeting.getRoomId() == null ? null : roomService.getById(meeting.getRoomId());
        String place = room == null ? "会议室#" + meeting.getRoomId() : room.getRoomName() + "（" + room.getBuilding() + "）";
        String content = "您被邀请参加《" + meeting.getTitle() + "》，时间 " + meeting.getStartTime().format(TIME_FMT)
                + " 至 " + meeting.getEndTime().format(TIME_FMT) + "，地点：" + place
                + "。请点击右上角铃铛图标确认是否出席。";
        messageService.send(inviteeId, meeting.getMeetingId(), "参会邀请", content);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirm(Integer id, LoginUser user) {
        MeetingParticipant p = getById(id);
        if (p == null) {
            throw new BusinessException(404, "参会记录不存在");
        }
        if (user != null && "普通工作人员".equals(user.getUserRole())
                && !user.getUserId().equals(p.getUserId())) {
            throw new BusinessException(403, "只能确认本人的参会邀请");
        }
        if (!"待确认".equals(p.getAttendStatus())) {
            throw new BusinessException(400, "只有待确认的参会记录可以确认出席");
        }
        Meeting meeting = meetingService.getById(p.getMeetingId());
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if ("已取消".equals(meeting.getMeetingStatus()) || "已驳回".equals(meeting.getMeetingStatus())) {
            throw new BusinessException(400, "会议已取消或已驳回，不能确认出席");
        }
        p.setAttendStatus("已确认");
        updateById(p);
        return "已确认出席";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String checkin(Integer id, LoginUser user) {
        MeetingParticipant p = getById(id);
        if (p == null) {
            throw new BusinessException(404, "参会记录不存在");
        }
        if ("已拒绝".equals(p.getAttendStatus())) {
            throw new BusinessException(400, "该参会人已拒绝邀请，不能签到");
        }
        if (user != null && "普通工作人员".equals(user.getUserRole())
                && !user.getUserId().equals(p.getUserId())) {
            throw new BusinessException(403, "只能为本人签到");
        }
        Meeting meeting = meetingService.getById(p.getMeetingId());
        if (meeting == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if ("待审批".equals(meeting.getMeetingStatus()) || "已驳回".equals(meeting.getMeetingStatus())
                || "已取消".equals(meeting.getMeetingStatus()) || "已结束".equals(meeting.getMeetingStatus())) {
            throw new BusinessException(400, "会议尚未通过或已结束/取消，不能签到");
        }
        long exists = checkinService.count(new LambdaQueryWrapper<MeetingCheckin>()
                .eq(MeetingCheckin::getMeetingId, p.getMeetingId())
                .eq(MeetingCheckin::getUserId, p.getUserId()));
        if (exists > 0) {
            throw new BusinessException(400, "该参会人已签到");
        }
        MeetingCheckin ck = new MeetingCheckin();
        ck.setMeetingId(p.getMeetingId());
        ck.setUserId(p.getUserId());
        ck.setCheckinTime(LocalDateTime.now());
        ck.setCheckinType("现场签到");
        checkinService.save(ck); // 触发器 tri_checkin_confirm 联动更新参会状态与签到时间
        return "签到成功，参会状态已由触发器自动更新";
    }
}
