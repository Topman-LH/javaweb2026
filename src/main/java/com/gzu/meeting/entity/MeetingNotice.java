package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议通知实体，对应表 meeting_notice。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_notice")
public class MeetingNotice {

    @com.baomidou.mybatisplus.annotation.TableId(value = "noticeId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer noticeId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("noticeType")
    private String noticeType;

    @com.baomidou.mybatisplus.annotation.TableField("content")
    private String content;

    @com.baomidou.mybatisplus.annotation.TableField("sendTime")
    private LocalDateTime sendTime;

    @com.baomidou.mybatisplus.annotation.TableField("sendStatus")
    private String sendStatus;

}
