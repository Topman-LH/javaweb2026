package com.gzu.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 注册请求体：角色不由客户端传入，服务端固定为普通工作人员。 */
@Data
public class RegisterDTO {

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    @Schema(description = "姓名", example = "陈晨")
    private String userName;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号必须为 11 位数字")
    @Schema(description = "手机号，同时作为登录账号", example = "13800000099")
    private String phone;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    @Schema(description = "登录密码 6~32 位", example = "abc12345")
    private String password;

    @NotNull(message = "所属部门不能为空")
    @Schema(description = "部门编号", example = "1")
    private Integer deptId;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    @Schema(description = "邮箱，可选", example = "chenchen@example.com")
    private String userEmail;
}
