package com.gzu.meeting.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 登录响应视图：只返回展示所需字段，不含密码哈希。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {

    private String token;
    private String tokenType;
    private Long expiresIn;
    private Integer userId;
    private String userName;
    private String userPhone;
    private String userRole;
    private Integer deptId;
    private LocalDateTime registerTime;
}
