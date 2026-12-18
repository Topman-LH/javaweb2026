package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议室实体，对应表 meeting_room。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_room")
public class MeetingRoom {

    @com.baomidou.mybatisplus.annotation.TableId(value = "roomId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer roomId;

    @com.baomidou.mybatisplus.annotation.TableField("roomName")
    private String roomName;

    @com.baomidou.mybatisplus.annotation.TableField("building")
    private String building;

    @com.baomidou.mybatisplus.annotation.TableField("floor")
    private String floor;

    @com.baomidou.mybatisplus.annotation.TableField("capacity")
    private Integer capacity;

    @com.baomidou.mybatisplus.annotation.TableField("equipment")
    private String equipment;

    @com.baomidou.mybatisplus.annotation.TableField("roomStatus")
    private String roomStatus;

}
