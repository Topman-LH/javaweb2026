package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 参会人员实体，对应表 meeting_participant。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_participant")
public class MeetingParticipant {

    @com.baomidou.mybatisplus.annotation.TableId(value = "participantId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer participantId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("userId")
    private Integer userId;

    @com.baomidou.mybatisplus.annotation.TableField("attendStatus")
    private String attendStatus;

    @com.baomidou.mybatisplus.annotation.TableField("checkinTime")
    private LocalDateTime checkinTime;

}
