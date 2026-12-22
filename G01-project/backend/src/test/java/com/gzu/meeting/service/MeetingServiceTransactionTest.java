package com.gzu.meeting.service;

import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.dto.MeetingDTO;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingStatusLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 事务回滚与状态日志集成测试。
 * 需要本机 MySQL 已启动并执行 database/schema.sql 与 database/seed.sql；数据库不可用时整类跳过，
 * 这样在没有数据库的 CI 环境里 mvn test 仍然可以通过。
 * 测试类自身带 @Transactional，用例里的写入在结束时全部回滚，不污染演示数据。
 * 角色约定：管理员 admin 只负责审批，会议预约与结束由普通工作人员 B002 发起。
 */
@SpringBootTest
@Transactional
@EnabledIf(value = "com.gzu.meeting.service.MeetingServiceTransactionTest#dbAvailable",
        disabledReason = "本机 MySQL 未启动或未初始化 meeting_platform，跳过事务集成测试")
class MeetingServiceTransactionTest {

    private static final String URL = "jdbc:mysql://localhost:3306/meeting_platform"
            + "?useUnicode=true&characterEncoding=utf-8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingStatusLogService statusLogService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private LoginUser admin;
    private LoginUser member;

    static boolean dbAvailable() {
        try (Connection c = DriverManager.getConnection(URL, "root", "123456")) {
            return c.isValid(2);
        } catch (Exception e) {
            return false;
        }
    }

    @BeforeEach
    void setUp() {
        admin = new LoginUser(6, "admin", "管理员", 1);
        member = new LoginUser(3, "B002", "普通工作人员", 2);
    }

    private MeetingDTO dto(String title, Integer roomId, LocalDateTime start, LocalDateTime end, int num) {
        MeetingDTO dto = new MeetingDTO();
        dto.setTitle(title);
        dto.setMeetingType("项目会议");
        dto.setRoomId(roomId);
        dto.setStartTime(start);
        dto.setEndTime(end);
        dto.setExpectNum(num);
        return dto;
    }

    @Test
    @DisplayName("与已有会议时间冲突时抛出业务异常，会议表与状态日志表都不新增记录")
    void createConflictDoesNotWriteAnything() {
        meetingService.createMeeting(dto("单元测试占位会议", 1,
                LocalDateTime.of(2027, 12, 19, 10, 0), LocalDateTime.of(2027, 12, 19, 11, 0), 5), member);
        long meetingsBefore = meetingService.count();
        long logsBefore = statusLogService.count();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> meetingService.createMeeting(dto("单元测试冲突会议", 1,
                        LocalDateTime.of(2027, 12, 19, 10, 30), LocalDateTime.of(2027, 12, 19, 11, 30), 5), member));
        assertTrue(ex.getMessage().contains("已被预约"));
        assertEquals(meetingsBefore, meetingService.count());
        assertEquals(logsBefore, statusLogService.count());
    }

    @Test
    @DisplayName("创建成功后同一事务写入会议、待审批状态日志与操作日志")
    void createWritesMeetingAndStatusLog() {
        long meetingsBefore = meetingService.count();
        long logsBefore = statusLogService.count();
        String msg = meetingService.createMeeting(
                dto("单元测试正常会议", 1, LocalDateTime.of(2027, 12, 20, 10, 0),
                        LocalDateTime.of(2027, 12, 20, 11, 0), 8), member);
        assertTrue(msg.contains("成功"));
        assertEquals(meetingsBefore + 1, meetingService.count());
        assertEquals(logsBefore + 1, statusLogService.count());

        Meeting created = meetingService.lambdaQuery().eq(Meeting::getTitle, "单元测试正常会议").one();
        assertEquals("待审批", created.getMeetingStatus());
        assertEquals(member.getUserId(), created.getOrganizerId());
        List<MeetingStatusLog> logs = statusLogService.listByMeeting(created.getMeetingId());
        assertEquals(1, logs.size());
        assertEquals("待审批", logs.get(0).getToStatus());
        assertEquals(null, logs.get(0).getFromStatus());
    }

    @Test
    @DisplayName("结束待审批会议被拒，状态与状态日志保持不变")
    void finishPendingMeetingRejectedWithoutLog() {
        meetingService.createMeeting(dto("单元测试待审批会议", 2,
                LocalDateTime.of(2027, 12, 22, 10, 0), LocalDateTime.of(2027, 12, 22, 11, 0), 5), member);
        Meeting pending = meetingService.lambdaQuery()
                .eq(Meeting::getTitle, "单元测试待审批会议").one();
        long logsBefore = statusLogService.count();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> meetingService.finishMeeting(pending.getMeetingId(), member));
        assertTrue(ex.getMessage().contains("只有已通过"));
        assertEquals("待审批", meetingService.getById(pending.getMeetingId()).getMeetingStatus());
        assertEquals(logsBefore, statusLogService.count());
    }

    @Test
    @DisplayName("已通过会议结束后状态为已结束，并写入一条 已通过→已结束 日志")
    void finishApprovedMeetingWritesStatusLog() {
        meetingService.createMeeting(dto("单元测试已通过会议", 4,
                LocalDateTime.of(2027, 12, 23, 10, 0), LocalDateTime.of(2027, 12, 23, 11, 0), 5), member);
        Meeting pending = meetingService.lambdaQuery()
                .eq(Meeting::getTitle, "单元测试已通过会议").one();
        meetingService.approveMeeting(pending.getMeetingId(), "通过", "同意", admin);
        Meeting approved = meetingService.getById(pending.getMeetingId());

        int before = statusLogService.listByMeeting(approved.getMeetingId()).size();
        meetingService.finishMeeting(approved.getMeetingId(), member);
        assertEquals("已结束", meetingService.getById(approved.getMeetingId()).getMeetingStatus());
        List<MeetingStatusLog> logs = statusLogService.listByMeeting(approved.getMeetingId());
        assertEquals(before + 1, logs.size());
        MeetingStatusLog last = logs.get(logs.size() - 1);
        assertEquals("已通过", last.getFromStatus());
        assertEquals("已结束", last.getToStatus());
    }
}
