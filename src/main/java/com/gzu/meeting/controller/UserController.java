package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.dto.UserDTO;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** User 基础 CRUD：列表、分页、单条、新增、编辑、删除；新增与改密使用 BCrypt。 */
@Tag(name = "用户管理", description = "系统用户维护与角色分配")
@RestController
@RequestMapping("/users")
public class UserController {

    private static final String DEFAULT_PASSWORD = "123456";

    @Autowired
    private UserService userService;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Operation(summary = "用户列表", description = "部门管理员只能查看本部门用户，不含管理员账号")
    @GetMapping
    public Result<List<User>> list() {
        return Result.success(userService.list(userWrapper()));
    }

    @Operation(summary = "用户分页", description = "部门管理员只能查看本部门用户，不含管理员账号")
    @GetMapping("/page")
    public Result<IPage<User>> page(@RequestParam(defaultValue = "1") int pageNum,
                                    @RequestParam(defaultValue = "5") int pageSize) {
        Page<User> page = new Page<>(pageNum, pageSize);
        return Result.success(userService.page(page, userWrapper()));
    }

    private LambdaQueryWrapper<User> userWrapper() {
        LoginUser user = CurrentUserContext.get();
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>().orderByAsc(User::getUserId);
        if (user != null && user.isDeptAdmin()) {
            wrapper.eq(User::getDeptId, user.getDeptId())
                   .ne(User::getUserRole, "管理员");
        }
        return wrapper;
    }

    @Operation(summary = "用户选项", description = "供邀请参会、选择反馈人等下拉框使用；管理员为独立管理岗位，不参与邀请，故仅返回普通工作人员（A001 等）的编号与账号名，不含手机号、邮箱与密码")
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (User u : userService.lambdaQuery()
                .eq(User::getUserRole, "普通工作人员")
                .orderByAsc(User::getUserName)
                .list()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("userId", u.getUserId());
            item.put("userName", u.getUserName());
            list.add(item);
        }
        return Result.success(list);
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    public Result<User> getById(@PathVariable Integer id) {
        User user = userService.getById(id);
        LoginUser current = CurrentUserContext.get();
        if (user != null && current != null && current.isDeptAdmin()
                && (!java.util.Objects.equals(user.getDeptId(), current.getDeptId())
                    || "管理员".equals(user.getUserRole()))) {
            throw new BusinessException(403, "部门管理员只能查看本部门用户");
        }
        return Result.success(user);
    }

    @Operation(summary = "新增用户", description = "密码为空时使用默认密码 123456，写入前用 BCrypt 加密")
    @PostMapping
    public Result<String> save(@Valid @RequestBody UserDTO dto) {
        User user = new User();
        user.setUserName(dto.getUserName());
        user.setUserPhone(dto.getUserPhone());
        user.setUserRole(dto.getUserRole());
        user.setDeptId(dto.getDeptId());
        user.setUserEmail(dto.getUserEmail());
        String raw = StringUtils.hasText(dto.getUserPWD()) ? dto.getUserPWD() : DEFAULT_PASSWORD;
        user.setUserPWD(passwordEncoder.encode(raw));
        user.setRegisterTime(LocalDateTime.now());
        return userService.save(user)
                ? Result.success("新增成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "编辑用户", description = "密码留空表示不修改；填写新密码时重新 BCrypt 加密")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @Valid @RequestBody UserDTO dto) {
        User old = userService.getById(id);
        if (old == null) {
            return Result.error(404, "用户不存在");
        }
        User user = new User();
        user.setUserId(id);
        user.setUserName(dto.getUserName());
        user.setUserPhone(dto.getUserPhone());
        user.setUserRole(dto.getUserRole());
        user.setDeptId(dto.getDeptId());
        user.setUserEmail(dto.getUserEmail());
        if (StringUtils.hasText(dto.getUserPWD())) {
            user.setUserPWD(passwordEncoder.encode(dto.getUserPWD()));
        }
        return userService.updateById(user)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除用户", description = "存在关联业务数据时由外键 RESTRICT 拦截，返回 400")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return userService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }
}
