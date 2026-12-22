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
import com.gzu.meeting.entity.Department;
import com.gzu.meeting.service.DepartmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Department 基础 CRUD：列表、分页、单条、新增、编辑、删除。 */
@Tag(name = "部门管理", description = "部门信息维护")
@RestController
@RequestMapping("/departments")
public class DepartmentController {

    @Autowired
    private DepartmentService departmentService;

    @Operation(summary = "列表查询", description = "部门管理员只能查看本部门")
    @GetMapping
    public Result<List<Department>> list() {
        return Result.success(departmentService.list(deptWrapper()));
    }

    @Operation(summary = "分页查询", description = "部门管理员只能查看本部门")
    @GetMapping("/page")
    public Result<IPage<Department>> page(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "5") int pageSize) {
        Page<Department> page = new Page<>(pageNum, pageSize);
        return Result.success(departmentService.page(page, deptWrapper()));
    }

    @Operation(summary = "详情查询")
    @GetMapping("/{id}")
    public Result<Department> getById(@PathVariable Integer id) {
        LoginUser current = CurrentUserContext.get();
        if (current != null && current.isDeptAdmin() && !id.equals(current.getDeptId())) {
            throw new BusinessException(403, "部门管理员只能查看本部门信息");
        }
        return Result.success(departmentService.getById(id));
    }

    private LambdaQueryWrapper<Department> deptWrapper() {
        LoginUser user = CurrentUserContext.get();
        LambdaQueryWrapper<Department> wrapper = new LambdaQueryWrapper<Department>().orderByAsc(Department::getDeptId);
        if (user != null && user.isDeptAdmin()) {
            wrapper.eq(Department::getDeptId, user.getDeptId());
        }
        return wrapper;
    }

    @Operation(summary = "新增记录")
    @PostMapping
    public Result<String> save(@RequestBody Department entity) {
        return departmentService.save(entity)
                ? Result.success("新增成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody Department entity) {
        entity.setDeptId(id);
        return departmentService.updateById(entity)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return departmentService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }
}
