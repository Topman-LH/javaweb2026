package com.gzu.meeting.validation;

import com.gzu.meeting.dto.LoginDTO;
import com.gzu.meeting.dto.MeetingDTO;
import com.gzu.meeting.dto.RegisterDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 参数校验单元测试：不启动 Spring 容器，只验证 DTO 上的 Bean Validation 注解是否按预期拦截。
 */
class DtoValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    private static Set<String> messages(Object dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    private static RegisterDTO validRegister() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUserName("测试用户");
        dto.setPhone("13800000099");
        dto.setPassword("secret123");
        dto.setDeptId(1);
        dto.setUserEmail("test@gzu.edu.cn");
        return dto;
    }

    private static MeetingDTO validMeeting() {
        MeetingDTO dto = new MeetingDTO();
        dto.setTitle("项目周会");
        dto.setMeetingType("项目会议");
        dto.setRoomId(1);
        dto.setStartTime(LocalDateTime.of(2027, 3, 1, 9, 0));
        dto.setEndTime(LocalDateTime.of(2027, 3, 1, 10, 0));
        dto.setExpectNum(10);
        return dto;
    }

    @Test
    @DisplayName("注册 DTO：合法数据没有任何校验错误")
    void registerDtoPassesWhenValid() {
        assertTrue(messages(validRegister()).isEmpty());
    }

    @Test
    @DisplayName("注册 DTO：手机号不是 11 位数字时报错")
    void registerDtoRejectsBadPhone() {
        RegisterDTO dto = validRegister();
        dto.setPhone("12345");
        assertTrue(messages(dto).contains("手机号必须为 11 位数字"));
    }

    @Test
    @DisplayName("注册 DTO：密码少于 6 位时报错")
    void registerDtoRejectsShortPassword() {
        RegisterDTO dto = validRegister();
        dto.setPassword("123");
        assertTrue(messages(dto).contains("密码长度需在 6~32 位之间"));
    }

    @Test
    @DisplayName("注册 DTO：姓名为空、部门为空时同时返回两条提示")
    void registerDtoRejectsBlankNameAndNullDept() {
        RegisterDTO dto = validRegister();
        dto.setUserName("  ");
        dto.setDeptId(null);
        Set<String> msgs = messages(dto);
        assertTrue(msgs.contains("姓名不能为空"));
        assertTrue(msgs.contains("所属部门不能为空"));
    }

    @Test
    @DisplayName("登录 DTO：校验账号格式，密码只要求非空（演示账号 A001 的密码与账号相同）")
    void loginDtoRejectsBadInput() {
        LoginDTO dto = new LoginDTO();
        dto.setPhone("1380000");
        dto.setPassword("1");
        Set<String> msgs = messages(dto);
        assertEquals(1, msgs.size());
        assertTrue(msgs.contains("账号格式不正确：手机号必须为 11 位数字，演示账号为 admin、AAA～LLL 或 A001 等"));

        LoginDTO ok = new LoginDTO();
        ok.setPhone("A001");
        ok.setPassword("A001");
        assertTrue(messages(ok).isEmpty());

        LoginDTO okAdmin = new LoginDTO();
        okAdmin.setPhone("admin");
        okAdmin.setPassword("111111");
        assertTrue(messages(okAdmin).isEmpty());
    }

    @Test
    @DisplayName("会议 DTO：合法数据通过")
    void meetingDtoPassesWhenValid() {
        assertTrue(messages(validMeeting()).isEmpty());
    }

    @Test
    @DisplayName("会议 DTO：主题为空、会议室为空、人数越界时报错")
    void meetingDtoRejectsBadFields() {
        MeetingDTO dto = validMeeting();
        dto.setTitle("");
        dto.setRoomId(null);
        dto.setExpectNum(600);
        Set<String> msgs = messages(dto);
        assertTrue(msgs.contains("会议主题不能为空"));
        assertTrue(msgs.contains("会议室不能为空"));
        assertTrue(msgs.contains("预计人数不能超过 500"));
        assertFalse(msgs.isEmpty());
    }

    @Test
    @DisplayName("会议 DTO：预计人数 0 与主题超长被拦截")
    void meetingDtoRejectsZeroNumAndLongTitle() {
        MeetingDTO dto = validMeeting();
        dto.setExpectNum(0);
        dto.setTitle("会".repeat(101));
        Set<String> msgs = messages(dto);
        assertTrue(msgs.contains("预计人数至少为 1"));
        assertTrue(msgs.contains("会议主题不能超过 100 个字符"));
    }
}
