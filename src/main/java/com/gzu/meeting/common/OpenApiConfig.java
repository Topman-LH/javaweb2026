package com.gzu.meeting.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI 文档元信息：标题、版本与说明。
 * 各控制器再通过 @Tag 与 @Operation 补充分组和接口摘要。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI meetingPlatformOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("会议预约与会务平台接口文档")
                .description("Java Web 后端开发技术课程设计：Spring Boot 3.3.13 + MyBatis-Plus 3.5.17 + JWT 认证，"
                        + "统一返回 Result，除 /auth/login 外的接口需在请求头携带 Authorization: Bearer <token>")
                .version("1.0.0")
                .contact(new Contact().name("会议预约与会务平台课程设计")));
    }
}
