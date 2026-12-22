package com.gzu.meeting.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 会议详情视图：对应 v_meeting_detail，一次联表返回会议室与发起人信息。 */
@Data
public class MeetingDetailVO {

    private Integer meetingId;
    private String title;
    private String meetingType;
    private Integer roomId;
    private String roomName;
    private String building;
    private Integer capacity;
    private Integer organizerId;
    private String organizerName;
    private String deptName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer expectNum;
    private String meetingStatus;
    private LocalDateTime createTime;
}
