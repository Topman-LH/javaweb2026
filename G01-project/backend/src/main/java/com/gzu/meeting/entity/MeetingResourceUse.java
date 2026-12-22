package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 资源使用实体，对应表 meeting_resource_use。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("meeting_resource_use")
public class MeetingResourceUse {

    @com.baomidou.mybatisplus.annotation.TableId(value = "useId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer useId;

    @com.baomidou.mybatisplus.annotation.TableField("meetingId")
    private Integer meetingId;

    @com.baomidou.mybatisplus.annotation.TableField("resourceId")
    private Integer resourceId;

    @com.baomidou.mybatisplus.annotation.TableField("useNum")
    private Integer useNum;

}
