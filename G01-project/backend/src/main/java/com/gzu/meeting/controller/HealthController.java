package com.gzu.meeting.controller;

import com.gzu.meeting.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查：不经过登录拦截器，供负载均衡或容器探针调用，访问路径为 /api/health。
 */
@Tag(name = "系统健康", description = "服务与数据库连接健康检查，无需 Token")
@RestController
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    @Autowired
    private DataSource dataSource;

    @Operation(summary = "健康检查", description = "返回 status、service、database 与服务器时间；数据库不可用时 business code 为 503")
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        boolean dbUp;
        try (Connection connection = dataSource.getConnection()) {
            dbUp = connection.isValid(2);
        } catch (Exception e) {
            dbUp = false;
            log.warn("健康检查获取数据库连接失败: {}", e.getMessage());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", dbUp ? "UP" : "DOWN");
        data.put("service", "meeting-platform");
        data.put("database", dbUp ? "UP" : "DOWN");
        data.put("time", LocalDateTime.now());
        return dbUp ? Result.success(data) : Result.error(503, "数据库连接异常");
    }
}
