package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议纪要实体，对应表 meeting_minutes。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_minutes")
public class MeetingMinutes {

    @com.baomidou.mybatisplus.annotation.TableId(value = "minutesId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer minutesId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("recorderId")
    private Integer recorderId;

    @com.baomidou.mybatisplus.annotation.TableField("content")
    private String content;

    @com.baomidou.mybatisplus.annotation.TableField("submitTime")
    private LocalDateTime submitTime;

}
