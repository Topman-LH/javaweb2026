package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 签到记录实体，对应表 meeting_checkin。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_checkin")
public class MeetingCheckin {

    @com.baomidou.mybatisplus.annotation.TableId(value = "checkinId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer checkinId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("userId")
    private Integer userId;

    @com.baomidou.mybatisplus.annotation.TableField("checkinTime")
    private LocalDateTime checkinTime;

    @com.baomidou.mybatisplus.annotation.TableField("checkinType")
    private String checkinType;

}
