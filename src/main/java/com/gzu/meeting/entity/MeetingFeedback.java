package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议反馈实体，对应表 meeting_feedback。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_feedback")
public class MeetingFeedback {

    @com.baomidou.mybatisplus.annotation.TableId(value = "feedbackId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer feedbackId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("userId")
    private Integer userId;

    @com.baomidou.mybatisplus.annotation.TableField("rating")
    private Integer rating;

    @com.baomidou.mybatisplus.annotation.TableField("comment")
    private String comment;

    @com.baomidou.mybatisplus.annotation.TableField("feedbackTime")
    private LocalDateTime feedbackTime;

}
