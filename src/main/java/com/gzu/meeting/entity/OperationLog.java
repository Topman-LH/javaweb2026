package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 操作日志实体，对应表 operation_log。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("operation_log")
public class OperationLog {

    @com.baomidou.mybatisplus.annotation.TableId(value = "logId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer logId;

    @com.baomidou.mybatisplus.annotation.TableField("userId")
    private Integer userId;

    @com.baomidou.mybatisplus.annotation.TableField("userName")
    private String userName;

    @com.baomidou.mybatisplus.annotation.TableField("operation")
    private String operation;

    @com.baomidou.mybatisplus.annotation.TableField("targetId")
    private Integer targetId;

    @com.baomidou.mybatisplus.annotation.TableField("detail")
    private String detail;

    @com.baomidou.mybatisplus.annotation.TableField("operTime")
    private LocalDateTime operTime;

}
