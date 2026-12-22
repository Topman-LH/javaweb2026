package com.gzu.meeting.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 全局异常处理：把校验异常、业务异常、数据库约束异常统一转换成 Result 结构，
 * 前端只需要判断 code，不必解析 Spring 默认的错误页或堆栈。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：Service 主动抛出，带业务状态码 */
    @ExceptionHandler(BusinessException.class)
    public Result<String> handleBusiness(BusinessException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    /** @Valid 校验请求体失败：取第一条字段错误提示 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<String> handleValid(MethodArgumentNotValidException e) {
        FieldError first = e.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String msg = first == null ? "请求参数校验失败" : first.getDefaultMessage();
        return Result.error(400, msg);
    }

    /** 表单参数绑定校验失败 */
    @ExceptionHandler(BindException.class)
    public Result<String> handleBind(BindException e) {
        FieldError first = e.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String msg = first == null ? "请求参数绑定失败" : first.getDefaultMessage();
        return Result.error(400, msg);
    }

    /** 方法参数上的约束校验失败（@RequestParam @Size 等） */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<String> handleConstraint(ConstraintViolationException e) {
        String msg = e.getConstraintViolations().stream().findFirst()
                .map(v -> v.getMessage()).orElse("请求参数不合法");
        return Result.error(400, msg);
    }

    /** 缺少必填查询参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<String> handleMissingParam(MissingServletRequestParameterException e) {
        return Result.error(400, "缺少必填参数：" + e.getParameterName());
    }

    /** 参数类型不匹配，如 /meetings/abc */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<String> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.error(400, "参数 " + e.getName() + " 类型不正确");
    }

    /** 请求体不是合法 JSON */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<String> handleUnreadable(HttpMessageNotReadableException e) {
        return Result.error(400, "请求体格式错误，请检查 JSON 与时间格式");
    }

    /** 数据库约束异常：唯一键、外键 RESTRICT、CHECK 约束等 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<String> handleDataIntegrity(DataIntegrityViolationException e) {
        String raw = e.getMostSpecificCause() == null ? "" : e.getMostSpecificCause().getMessage();
        log.warn("数据库约束异常: {}", raw);
        String msg = "数据不符合数据库约束";
        if (raw != null) {
            if (raw.contains("uk_user_phone") || raw.contains("uk_room_name")
                    || raw.contains("uk_dept_name") || raw.contains("uk_part_meeting_user")
                    || raw.contains("uk_feedback_meeting_user") || raw.contains("uk_checkin_meeting_user")
                    || raw.contains("uk_minutes_meeting") || raw.contains("uk_use_meeting_res")
                    || raw.contains("uk_res_name")) {
                msg = "记录已存在，违反唯一约束";
            } else if (raw.contains("Cannot delete or update a parent row") || raw.contains("foreign key constraint fails")) {
                msg = "该记录存在关联业务数据，不能删除或修改";
            } else if (raw.contains("chk_")) {
                msg = "数据不满足 CHECK 约束（取值范围或大小关系不合法）";
            }
        }
        return Result.error(400, msg);
    }

    /** MySQL 8 的 CHECK 约束在 MyBatis 中可能以 UncategorizedSQLException 抛出（错误码 3819） */
    @ExceptionHandler(UncategorizedSQLException.class)
    public Result<String> handleUncategorized(UncategorizedSQLException e) {
        String raw = e.getMessage() == null ? "" : e.getMessage();
        log.warn("数据库执行异常: {}", raw);
        if (raw.contains("Check constraint") || raw.contains("3819")) {
            return Result.error(400, "数据不满足 CHECK 约束（取值范围或大小关系不合法）");
        }
        return Result.error(500, "服务器内部错误，请稍后重试");
    }

    @ExceptionHandler(Exception.class)
    public Result<String> handleException(Exception e, HttpServletRequest request) {
        log.error("未处理异常: {} {}", request.getMethod(), request.getRequestURI(), e);
        return Result.error(500, "服务器内部错误，请稍后重试");
    }
}
