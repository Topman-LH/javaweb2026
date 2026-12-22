package com.gzu.meeting.mapper;

import com.gzu.meeting.vo.ApprovalDetailVO;
import com.gzu.meeting.vo.MeetingDetailVO;
import com.gzu.meeting.vo.ParticipantDetailVO;
import com.gzu.meeting.vo.RoomUsageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 多表关联查询：直接读取 4 个视图，一次 SQL 返回 VO，避免逐条查询造成 N+1。
 */
@Mapper
public interface ViewQueryMapper {

    @Select("SELECT meetingId, title, meetingType, roomId, roomName, building, capacity, "
            + "organizerId, organizerName, deptName, startTime, endTime, expectNum, meetingStatus, createTime "
            + "FROM v_meeting_detail WHERE meetingId = #{meetingId}")
    MeetingDetailVO selectMeetingDetail(@Param("meetingId") Integer meetingId);

    @Select("SELECT roomId, roomName, capacity, meetingCount, approvedCount "
            + "FROM v_room_usage ORDER BY meetingCount DESC, roomId ASC")
    List<RoomUsageVO> selectRoomUsage();

    @Select("<script>"
            + "SELECT participantId, meetingId, title, startTime, userId, userName, userPhone, deptId, "
            + "attendStatus, checkinTime, hasCheckin FROM v_participant_detail "
            + "<where><if test='meetingId != null'>meetingId = #{meetingId}</if></where> "
            + "ORDER BY participantId DESC"
            + "</script>")
    List<ParticipantDetailVO> selectParticipantDetail(@Param("meetingId") Integer meetingId);

    @Select("<script>"
            + "SELECT approvalId, meetingId, title, approverId, approverName, approvalResult, opinion, approveTime "
            + "FROM v_approval_detail "
            + "<where><if test='meetingId != null'>meetingId = #{meetingId}</if></where> "
            + "ORDER BY approvalId DESC"
            + "</script>")
    List<ApprovalDetailVO> selectApprovalDetail(@Param("meetingId") Integer meetingId);
}
