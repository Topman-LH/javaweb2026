package com.gzu.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.entity.MeetingNotice;
import com.gzu.meeting.entity.MeetingRoom;
import com.gzu.meeting.mapper.StatMapper;
import com.gzu.meeting.mapper.ViewQueryMapper;
import com.gzu.meeting.service.*;
import com.gzu.meeting.vo.RoomUsageVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 运营总览与统计报表。 */
@Tag(name = "运营看板", description = "会议数量、会议室使用率与类型分布统计")
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @Autowired private StatMapper statMapper;
    @Autowired private ViewQueryMapper viewQueryMapper;
    @Autowired private MeetingService meetingService;
    @Autowired private MeetingRoomService roomService;
    @Autowired private UserService userService;
    @Autowired private MeetingParticipantService participantService;
    @Autowired private MeetingNoticeService noticeService;
    @Autowired private DataScope dataScope;

    @Operation(summary = "总览指标", description = "管理员返回全平台数据；普通工作人员按数据范围只统计本人发起或参与的会议、本人参会与相关通知")
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        meetingService.syncExpiredMeetings();
        LoginUser user = CurrentUserContext.get();
        Map<String, Object> m = new HashMap<>();
        if (dataScope.visibleMeetingIds(user) != null) {
            Set<Integer> ids = dataScope.visibleMeetingIds(user);
            int approved = 0;
            int pending = 0;
            if (ids != null && !ids.isEmpty()) {
                List<Meeting> visible = meetingService.lambdaQuery().in(Meeting::getMeetingId, ids).list();
                for (Meeting mt : visible) {
                    if ("已通过".equals(mt.getMeetingStatus())) {
                        approved++;
                    } else if ("待审批".equals(mt.getMeetingStatus())) {
                        pending++;
                    }
                }
                m.put("noticeTotal", noticeService.lambdaQuery().in(MeetingNotice::getMeetingId, ids).count());
            } else {
                m.put("noticeTotal", 0L);
            }
            m.put("meetingTotal", ids == null ? 0 : ids.size());
            m.put("meetingApproved", approved);
            m.put("meetingPending", pending);
            m.put("participantTotal", participantService.lambdaQuery()
                    .eq(MeetingParticipant::getUserId, user.getUserId()).count());
        } else {
            m.put("meetingTotal", meetingService.count());
            m.put("meetingApproved", meetingService.lambdaQuery()
                    .eq(Meeting::getMeetingStatus, "已通过").count());
            m.put("meetingPending", meetingService.lambdaQuery()
                    .eq(Meeting::getMeetingStatus, "待审批").count());
            m.put("participantTotal", participantService.count());
            m.put("noticeTotal", noticeService.count());
        }
        m.put("roomTotal", roomService.count());
        m.put("roomAvailable", roomService.lambdaQuery()
                .eq(MeetingRoom::getRoomStatus, "可用").count());
        m.put("userTotal", userService.count());
        return Result.success(m);
    }

    @Operation(summary = "会议室使用统计（视图 v_room_usage）", description = "返回 RoomUsageVO 列表：会议室容量、会议总数与已通过/已结束数")
    @GetMapping("/room-usage")
    public Result<java.util.List<RoomUsageVO>> roomUsage() {
        return Result.success(viewQueryMapper.selectRoomUsage());
    }

    @Operation(summary = "会议类型分布")
    @GetMapping("/type-distribution")
    public Result<Object> typeDistribution() {
        return Result.success(statMapper.meetingTypeDistribution());
    }

    @Operation(summary = "参会确认状态分布")
    @GetMapping("/attend-distribution")
    public Result<Object> attendDistribution() {
        return Result.success(statMapper.attendStatusDistribution());
    }

    @Operation(summary = "月度会议数量")
    @GetMapping("/monthly")
    public Result<Object> monthly() {
        return Result.success(statMapper.monthlyMeetingCount());
    }

    @Operation(summary = "反馈评分汇总")
    @GetMapping("/feedback-summary")
    public Result<Object> feedbackSummary() {
        return Result.success(statMapper.feedbackSummary());
    }
}
