package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 会议资源实体，对应表 meeting_resource。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_resource")
public class MeetingResource {

    @com.baomidou.mybatisplus.annotation.TableId(value = "resourceId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer resourceId;

    @com.baomidou.mybatisplus.annotation.TableField("resourceName")
    private String resourceName;

    @com.baomidou.mybatisplus.annotation.TableField("resourceType")
    private String resourceType;

    @com.baomidou.mybatisplus.annotation.TableField("stock")
    private Integer stock;

    @com.baomidou.mybatisplus.annotation.TableField("resourceStatus")
    private String resourceStatus;

}
