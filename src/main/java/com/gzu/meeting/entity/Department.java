package com.gzu.meeting.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** 部门实体，对应表 department。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("department")
public class Department {

    @com.baomidou.mybatisplus.annotation.TableId(value = "deptId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer deptId;

    @com.baomidou.mybatisplus.annotation.TableField("deptName")
    private String deptName;

    @com.baomidou.mybatisplus.annotation.TableField("deptDesc")
    private String deptDesc;

    @com.baomidou.mybatisplus.annotation.TableField("createTime")
    private LocalDateTime createTime;

}
