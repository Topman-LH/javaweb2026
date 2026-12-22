package com.gzu.meeting.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增、编辑用户的请求体；密码为空时新增使用默认密码 123456。 */
@Data
public class UserDTO {

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String userName;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号必须为 11 位数字")
    private String userPhone;

    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "管理员|普通工作人员", message = "角色取值不合法")
    private String userRole;

    @NotNull(message = "所属部门不能为空")
    private Integer deptId;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String userEmail;

    @Size(min = 6, max = 32, message = "密码长度必须在 6 到 32 位之间")
    private String userPWD;
}
