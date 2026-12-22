package com.gzu.meeting;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 会议预约与会务平台启动类。 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.gzu.meeting.mapper")
public class MeetingPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(MeetingPlatformApplication.class, args);
    }
}
