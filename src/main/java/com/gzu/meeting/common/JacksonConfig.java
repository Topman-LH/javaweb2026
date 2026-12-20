package com.gzu.meeting.common;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 让 LocalDateTime 同时接受两种常见格式：
 * yyyy-MM-dd HH:mm:ss（Apifox / curl 手工输入）与 yyyy-MM-ddTHH:mm（前端 datetime-local）。
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer localDateTimeCustomizer() {
        return builder -> builder.deserializerByType(LocalDateTime.class, new StdDeserializer<LocalDateTime>(LocalDateTime.class) {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
                String text = p.getText().trim();
                String normalized = text.replace('T', ' ');
                if (normalized.length() == 16) normalized = normalized + ":00";
                if (normalized.length() == 10) normalized = normalized + " 00:00:00";
                return LocalDateTime.parse(normalized, FMT);
            }
        });
    }
}
