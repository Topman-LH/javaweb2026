package com.gzu.meeting.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会议状态变更日志，对应表 meeting_status_log。
 * 每次状态流转写入一条：谁、把哪场会议、从什么状态改成什么状态、备注与时间。
 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_status_log")
public class MeetingStatusLog {

    @com.baomidou.mybatisplus.annotation.TableId(value = "statusLogId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer statusLogId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    /** 变更前状态，新建预约时为空 */
    @com.baomidou.mybatisplus.annotation.TableField("fromStatus")
    private String fromStatus;

    @com.baomidou.mybatisplus.annotation.TableField("toStatus")
    private String toStatus;

    @com.baomidou.mybatisplus.annotation.TableField("operatorId")
    private Integer operatorId;

    @com.baomidou.mybatisplus.annotation.TableField("operatorName")
    private String operatorName;

    @com.baomidou.mybatisplus.annotation.TableField("remark")
    private String remark;

    @com.baomidou.mybatisplus.annotation.TableField("operTime")
    private LocalDateTime operTime;
}
