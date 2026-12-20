package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.JwtUtil;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.dto.LoginDTO;
import com.gzu.meeting.dto.RegisterDTO;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.service.DepartmentService;
import com.gzu.meeting.service.UserService;
import com.gzu.meeting.vo.LoginVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/** 认证接口：注册（BCrypt 入库）、登录（签发 JWT）、退出登录。 */
@Tag(name = "认证管理", description = "注册账号、登录签发 JWT、退出登录")
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Operation(summary = "注册账号", description = "校验姓名、手机号、密码与部门；手机号唯一，角色固定为普通工作人员，密码 BCrypt 加密后入库，注册后需登录")
    @PostMapping("/register")
    public Result<String> register(@Valid @RequestBody RegisterDTO dto) {
        String name = dto.getUserName().trim();
        // 账号名是登录凭据之一，禁止与演示账号重名，避免身份混淆
        if (name.equalsIgnoreCase("admin")
                || name.matches("(?i)[A-L]{3}")
                || name.matches("(?i)[A-L]\\d{3}")) {
            throw new BusinessException(400, "该账号名为系统保留名称，请更换");
        }
        long nameExists = userService.count(new LambdaQueryWrapper<User>()
                .eq(User::getUserName, name));
        if (nameExists > 0) {
            throw new BusinessException(400, "该账号名已存在");
        }
        long exists = userService.count(new LambdaQueryWrapper<User>()
                .eq(User::getUserPhone, dto.getPhone()));
        if (exists > 0) {
            throw new BusinessException(400, "该手机号已注册");
        }
        if (departmentService.getById(dto.getDeptId()) == null) {
            throw new BusinessException(400, "所属部门不存在");
        }
        User user = new User();
        user.setUserName(name);
        user.setUserPhone(dto.getPhone());
        user.setUserPWD(passwordEncoder.encode(dto.getPassword()));
        user.setUserRole("普通工作人员");
        user.setDeptId(dto.getDeptId());
        user.setUserEmail(dto.getUserEmail());
        user.setRegisterTime(LocalDateTime.now());
        userService.save(user);
        return Result.success("注册成功，请使用手机号登录");
    }

    @Operation(summary = "登录", description = "请求体为账号与密码：账号可填 11 位手机号，或演示账号 admin、AAA～LLL 或 A001 等；校验通过返回 token、tokenType、expiresIn 与用户信息，不返回密码哈希")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        String account = dto.getPhone();
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<>();
        // 11 位数字按手机号查，其余按姓名（演示账号 admin/AAA～LLL/A001 等）查
        if (account.matches("^1\\d{10}$")) {
            query.eq(User::getUserPhone, account);
        } else {
            query.eq(User::getUserName, account);
        }
        User user = userService.getOne(query.last("LIMIT 1"));
        // 账号不存在与密码错误返回同一提示，避免暴露账号是否注册
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getUserPWD())) {
            throw new BusinessException(401, "账号或密码错误");
        }

        LoginUser loginUser = new LoginUser(user.getUserId(), user.getUserName(),
                user.getUserRole(), user.getDeptId());
        String token = jwtUtil.generateToken(loginUser);

        LoginVO vo = new LoginVO(token, "Bearer", jwtUtil.getExpiration() / 1000,
                user.getUserId(), user.getUserName(), user.getUserPhone(), user.getUserRole(),
                user.getDeptId(), user.getRegisterTime());
        return Result.success(vo);
    }

    @Operation(summary = "退出登录", description = "JWT 为无状态令牌，服务端返回成功，前端清除本地 token")
    @PostMapping("/logout")
    public Result<String> logout() {
        return Result.success("已退出登录");
    }
}
