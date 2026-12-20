package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingResource;
import com.gzu.meeting.service.MeetingResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** MeetingResource 基础 CRUD：列表、分页、单条、新增、编辑、删除。 */
@Tag(name = "会议资源", description = "会议设备、物料与服务资源台账")
@RestController
@RequestMapping("/resources")
public class MeetingResourceController {

    @Autowired
    private MeetingResourceService resourceService;

    @Operation(summary = "列表查询")
    @GetMapping
    public Result<List<MeetingResource>> list() {
        return Result.success(resourceService.list());
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public Result<IPage<MeetingResource>> page(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "5") int pageSize) {
        Page<MeetingResource> page = new Page<>(pageNum, pageSize);
        return Result.success(resourceService.page(page));
    }

    @Operation(summary = "详情查询")
    @GetMapping("/{id}")
    public Result<MeetingResource> getById(@PathVariable Integer id) {
        return Result.success(resourceService.getById(id));
    }

    @Operation(summary = "新增记录")
    @PostMapping
    public Result<String> save(@RequestBody MeetingResource entity) {
        return resourceService.save(entity)
                ? Result.success("新增成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingResource entity) {
        entity.setResourceId(id);
        return resourceService.updateById(entity)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return resourceService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }
}
