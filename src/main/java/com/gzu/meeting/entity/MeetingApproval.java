package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 审批记录实体，对应表 meeting_approval。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_approval")
public class MeetingApproval {

    @com.baomidou.mybatisplus.annotation.TableId(value = "approvalId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer approvalId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("approverId")
    private Integer approverId;

    @com.baomidou.mybatisplus.annotation.TableField("approvalResult")
    private String approvalResult;

    @com.baomidou.mybatisplus.annotation.TableField("opinion")
    private String opinion;

    @com.baomidou.mybatisplus.annotation.TableField("approveTime")
    private LocalDateTime approveTime;

}
