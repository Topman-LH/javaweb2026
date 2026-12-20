package com.gzu.meeting.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.gzu.meeting.common.Result;
import com.gzu.meeting.entity.MeetingRoom;
import com.gzu.meeting.service.MeetingRoomService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** MeetingRoom 基础 CRUD：列表、分页、单条、新增、编辑、删除。 */
@Tag(name = "会议室管理", description = "会议室容量、设备与状态维护")
@RestController
@RequestMapping("/rooms")
public class MeetingRoomController {

    @Autowired
    private MeetingRoomService roomService;

    @Operation(summary = "列表查询")
    @GetMapping
    public Result<List<MeetingRoom>> list() {
        return Result.success(roomService.list());
    }

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public Result<IPage<MeetingRoom>> page(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "5") int pageSize) {
        Page<MeetingRoom> page = new Page<>(pageNum, pageSize);
        return Result.success(roomService.page(page));
    }

    @Operation(summary = "详情查询")
    @GetMapping("/{id}")
    public Result<MeetingRoom> getById(@PathVariable Integer id) {
        return Result.success(roomService.getById(id));
    }

    @Operation(summary = "新增记录")
    @PostMapping
    public Result<String> save(@RequestBody MeetingRoom entity) {
        return roomService.save(entity)
                ? Result.success("新增成功")
                : Result.error(500, "新增失败");
    }

    @Operation(summary = "修改记录")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody MeetingRoom entity) {
        entity.setRoomId(id);
        return roomService.updateById(entity)
                ? Result.success("更新成功")
                : Result.error(500, "更新失败");
    }

    @Operation(summary = "删除记录")
    @DeleteMapping("/{id}")
    public Result<String> remove(@PathVariable Integer id) {
        return roomService.removeById(id)
                ? Result.success("删除成功")
                : Result.error(500, "删除失败：该记录存在关联业务数据");
    }
}
