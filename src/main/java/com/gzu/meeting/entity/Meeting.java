package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议实体，对应表 meeting。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting")
public class Meeting {

    @com.baomidou.mybatisplus.annotation.TableId(value = "meetingId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("title")
    private String title;

    @com.baomidou.mybatisplus.annotation.TableField("meetingType")
    private String meetingType;

    @com.baomidou.mybatisplus.annotation.TableField("roomId")
    private Integer roomId;

    @com.baomidou.mybatisplus.annotation.TableField("organizerId")
    private Integer organizerId;

    @com.baomidou.mybatisplus.annotation.TableField("startTime")
    private LocalDateTime startTime;

    @com.baomidou.mybatisplus.annotation.TableField("endTime")
    private LocalDateTime endTime;

    @com.baomidou.mybatisplus.annotation.TableField("expectNum")
    private Integer expectNum;

    @com.baomidou.mybatisplus.annotation.TableField("meetingStatus")
    private String meetingStatus;

    @com.baomidou.mybatisplus.annotation.TableField("remark")
    private String remark;

    @com.baomidou.mybatisplus.annotation.TableField("createTime")
    private LocalDateTime createTime;

}
