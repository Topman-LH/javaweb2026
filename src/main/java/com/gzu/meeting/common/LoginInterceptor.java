package com.gzu.meeting.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.service.UserService;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 登录拦截器：
 * 1) 读取 Authorization: Bearer <JWT>，验签解析出 LoginUser 写入 CurrentUserContext；
 * 2) 按 角色 -> 模块白名单判断模块访问权限；
 * 3) 普通工作人员对只读模块（会议室、资源、通知、签到、纪要）只允许 GET；消息模块仅允许操作本人消息。
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(LoginInterceptor.class);

    public static final String AUTH_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    /** 角色 -> 可访问模块（模块即 Controller 第一段路径），null 表示管理员不受限制。 */
    private static final Map<String, Set<String>> ROLE_RULES = new HashMap<>();

    /** 只读模块：普通工作人员只能 GET。 */
    private static final Set<String> READONLY_MODULES = new HashSet<>(
            Arrays.asList("rooms", "resources", "notices", "checkins", "minutes"));

    static {
        ROLE_RULES.put("管理员", null);
        ROLE_RULES.put("部门管理员", set("dashboard", "meetings", "approvals", "participants",
                "checkins", "notices", "feedbacks", "minutes", "rooms", "resources", "resource-uses",
                "users", "departments"));
        ROLE_RULES.put("普通工作人员", set("dashboard", "rooms", "meetings", "participants",
                "checkins", "notices", "feedbacks", "minutes", "resources", "resource-uses", "messages"));
    }

    private static Set<String> set(String... items) {
        return new HashSet<>(Arrays.asList(items));
    }

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserService userService;

    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        // 1. 取 Authorization 请求头并检查 Bearer 前缀
        String authHeader = request.getHeader(AUTH_HEADER);
        if (authHeader == null || authHeader.isBlank()) {
            return writeError(response, 401, "未携带 Token，请先登录");
        }
        if (!authHeader.startsWith(BEARER_PREFIX)) {
            return writeError(response, 401, "Token 格式错误，应为 'Bearer <token>'");
        }
        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            return writeError(response, 401, "未携带 Token，请先登录");
        }

        // 2. 解析 JWT，失败说明签名不符或已过期
        LoginUser tokenUser = jwtUtil.toLoginUser(token);
        if (tokenUser == null || tokenUser.getUserId() == null) {
            return writeError(response, 401, "Token 无效或已过期，请重新登录");
        }

        // 2.1 按 userId 回查数据库，以最新的角色/部门为准，使改角色、改部门、删除用户即时生效
        User dbUser = userService.getById(tokenUser.getUserId());
        if (dbUser == null) {
            return writeError(response, 401, "账号不存在或已被删除，请重新登录");
        }
        LoginUser user = new LoginUser(dbUser.getUserId(), dbUser.getUserName(),
                dbUser.getUserRole(), dbUser.getDeptId());

        // 3. 角色模块白名单
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        String module = moduleOf(path);
        // 普通工作人员邀请参会/选择反馈人时只需读取精简用户选项，不受“用户管理”模块限制
        boolean userOptions = "users".equals(module) && "/users/options".equals(path)
                && HttpMethod.GET.matches(request.getMethod());
        Set<String> allowed = ROLE_RULES.get(user.getUserRole());
        if (allowed == null && !user.isAdmin()) {
            allowed = set("dashboard");
        }
        if (!userOptions && allowed != null && !allowed.contains(module)) {
            return writeError(response, 403,
                    "当前角色【" + user.getUserRole() + "】无权访问【" + module + "】模块");
        }

        // 4. 普通工作人员对只读模块只能查询
        if ("普通工作人员".equals(user.getUserRole()) && !HttpMethod.GET.matches(request.getMethod())
                && READONLY_MODULES.contains(module)) {
            return writeError(response, 403,
                    "当前角色【" + user.getUserRole() + "】对【" + module + "】只有查看权限");
        }

        // 5. 部门管理员只保留本部门会议的审批操作，其余业务模块只读
        if (user.isDeptAdmin() && !HttpMethod.GET.matches(request.getMethod())) {
            boolean approveOperation = "PUT".equals(request.getMethod())
                    && path.matches("/meetings/\\d+/(approve|reject)");
            if (!approveOperation) {
                return writeError(response, 403, "部门管理员只有本部门会议的审批权限，其他操作为只读");
            }
        }

        CurrentUserContext.set(user);
        log.debug("鉴权通过: userId={}, userName={}, role={}, {} {}",
                user.getUserId(), user.getUserName(), user.getUserRole(),
                request.getMethod(), path);
        return true;
    }

    /** 从 /meetings/page 中取出 "meetings"。 */
    private static String moduleOf(String path) {
        String p = path.startsWith("/") ? path.substring(1) : path;
        int idx = p.indexOf('/');
        return idx < 0 ? p : p.substring(0, idx);
    }

    private boolean writeError(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(200);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(mapper.writeValueAsString(Result.error(code, message)));
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        CurrentUserContext.clear();
    }
}
