package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.CurrentUserContext;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.OperationLog;
import com.gzu.meeting.service.OperationLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 操作日志 接口。 */
@Tag(name = "操作日志", description = "关键业务操作审计日志")
@RestController
@RequestMapping("/logs")
public class OperationLogController {

    @Autowired private OperationLogService svc;

    /** 操作日志是系统审计记录：仅总管理员可查看，任何角色都不得手工增删改。 */
    private void requireAdmin() {
        LoginUser user = CurrentUserContext.get();
        if (user == null || !user.isAdmin()) {
            throw new BusinessException(403, "操作日志仅总管理员可查看");
        }
    }

    @Operation(summary = "列表查询", description = "仅总管理员可查看全部操作日志")
    @GetMapping
    public Result<List<OperationLog>> list(@RequestParam(required = false) Integer filterId) {
        requireAdmin();
        LambdaQueryWrapper<OperationLog> w = new LambdaQueryWrapper<OperationLog>()
                .eq(filterId != null, OperationLog::getTargetId, filterId)
                .orderByDesc(OperationLog::getOperTime);
        return Result.success(svc.list(w));
    }

    @Operation(summary = "分页查询", description = "仅总管理员可查看全部操作日志")
    @GetMapping("/page")
    public Result<IPage<OperationLog>> page(@RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "8") int pageSize) {
        requireAdmin();
        return Result.success(svc.page(new Page<>(pageNum, pageSize)));
    }

    @Operation(summary = "详情查询", description = "仅总管理员可查看")
    @GetMapping("/{id}")
    public Result<OperationLog> getById(@PathVariable Integer id) {
        requireAdmin();
        return Result.success(svc.getById(id));
    }

    @Operation(summary = "新增记录", description = "审计日志由系统自动生成，禁止手工新增")
    @PostMapping
    public Result<String> save(@RequestBody OperationLog entity) {
        throw new BusinessException(403, "操作日志由系统自动生成，不支持手工新增");
    }

    @Operation(summary = "修改记录", description = "审计日志不可篡改，禁止手工修改")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody OperationLog entity) {
        throw new BusinessException(403, "操作日志不可篡改，不支持手工修改");
    }

    @Operation(summary = "删除记录", description = "审计日志不可删除，禁止手工删除")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        throw new BusinessException(403, "操作日志不可删除，不支持手工删除");
    }
}
