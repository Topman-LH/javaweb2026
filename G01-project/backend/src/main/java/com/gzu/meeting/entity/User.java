package com.gzu.meeting.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.ToString;
import java.time.LocalDateTime;

/** 系统用户实体，对应表 users。 */
@Data
@com.baomidou.mybatisplus.annotation.TableName("users")
public class User {

    @com.baomidou.mybatisplus.annotation.TableId(value = "userId", type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Integer userId;

    @com.baomidou.mybatisplus.annotation.TableField("userName")
    private String userName;

    @com.baomidou.mybatisplus.annotation.TableField("userPhone")
    private String userPhone;

    @ToString.Exclude
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @com.baomidou.mybatisplus.annotation.TableField("userPWD")
    private String userPWD;

    @com.baomidou.mybatisplus.annotation.TableField("userRole")
    private String userRole;

    @com.baomidou.mybatisplus.annotation.TableField("deptId")
    private Integer deptId;

    @com.baomidou.mybatisplus.annotation.TableField("userEmail")
    private String userEmail;

    @com.baomidou.mybatisplus.annotation.TableField("registerTime")
    private LocalDateTime registerTime;

}
