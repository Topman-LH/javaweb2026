package com.gzu.meeting.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 审批明细视图：对应 v_approval_detail，含会议标题与审批人姓名。 */
@Data
public class ApprovalDetailVO {

    private Integer approvalId;
    private Integer meetingId;
    private String title;
    private Integer approverId;
    private String approverName;
    private String approvalResult;
    private String opinion;
    private LocalDateTime approveTime;
}
