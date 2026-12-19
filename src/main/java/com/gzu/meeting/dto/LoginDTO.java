package com.gzu.meeting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** 登录请求体。 */
@Data
public class LoginDTO {

    /** 登录账号：11 位手机号，或演示账号 admin、部门管理员 AAA～LLL、普通用户 A001 等（字段名沿用 phone 保持接口兼容）。 */
    @NotBlank(message = "账号不能为空")
    @Pattern(regexp = "^$|^1\\d{10}$|^0\\d{2}$|^[A-Za-z][A-Za-z0-9_]{1,29}$",
            message = "账号格式不正确：手机号必须为 11 位数字，演示账号为 admin、AAA～LLL 或 A001 等")
    private String phone;

    @NotBlank(message = "密码不能为空")
    private String password;
}
