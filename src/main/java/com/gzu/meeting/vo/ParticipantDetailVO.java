package com.gzu.meeting.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 参会明细视图：对应 v_participant_detail，含会议标题、用户与签到状态。 */
@Data
public class ParticipantDetailVO {

    private Integer participantId;
    private Integer meetingId;
    private String title;
    private LocalDateTime startTime;
    private Integer userId;
    private String userName;
    private String userPhone;
    private Integer deptId;
    private String attendStatus;
    private LocalDateTime checkinTime;
    private Boolean hasCheckin;
}
