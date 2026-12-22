# 数据库设计说明

会议预约与会务平台使用 MySQL 9.6，库名 meeting_platform，字符集 utf8mb4。建库脚本为 `database/schema.sql`，演示数据为 `database/seed.sql`。本篇说明表结构、视图、触发器和存储过程，字段命名沿用驼峰风格，MyBatis-Plus 关闭下划线转驼峰映射。

## 一、总体结构

库内共 15 张表：部门与用户 2 张，会议室与资源 2 张，会议主表 1 张，参会、签到、通知、纪要、反馈、审批、资源使用 7 张业务关联表，操作日志、状态日志、站内消息 3 张记录表。前端仅开放会议预约、审批、参会、签到、通知、反馈、会议室、部门、用户这条闭环链路；会议资源、资源使用、会议纪要、操作日志作为数据库与接口层的课程考核点保留，不出现在操作菜单中。演示账号共 253 个：总管理员 1、部门管理员 12、普通工作人员 240（每部门 20 人）。另有 4 个视图、4 个触发器、2 个存储过程和 8 个复合索引。

角色分为三类：管理员（总管理员）、部门管理员、普通工作人员。`users.userRole` 上用 CHECK 约束限定取值。部门管理员的 `deptId` 决定其审批范围。

## 二、ER 图

数据库共 15 张表，按业务域拆成六张局部 E-R 图。图 1 是部门与用户，图 3 是会议资源，这两张覆盖组织与会议室资源；图 2 与图 4 到图 6 覆盖会议、参会、审批、通知、反馈与日志。

![部门与用户 ER 图](images/ER图-部门与用户.png)

图 1 部门与用户

![会议预约 ER 图](images/ER图-会议预约.png)

图 2 会议预约

![会议资源 ER 图](images/ER图-会议资源.png)

图 3 会议资源

![参会与签到 ER 图](images/ER图-参会与签到.png)

图 4 参会与签到

![审批纪要与状态日志 ER 图](images/ER图-审批纪要与状态日志.png)

图 5 审批、纪要与状态日志

![通知反馈与操作日志 ER 图](images/ER图-通知反馈与操作日志.png)

图 6 通知、反馈、站内消息与操作日志

## 三、表结构


### 1. 部门表（`department`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| deptId | INT | NOT NULL AUTO_INCREMENT |  |
| deptName | VARCHAR(50) | NOT NULL |  |
| deptDesc | VARCHAR(200) | DEFAULT NULL |  |
| createTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (deptId)；UNIQUE KEY uk_dept_name (deptName)。


### 2. 用户表（角色：管理员 / 部门管理员 / 普通工作人员）（`users`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| userId | INT | NOT NULL AUTO_INCREMENT |  |
| userName | VARCHAR(50) | NOT NULL |  |
| userPhone | VARCHAR(11) | NOT NULL |  |
| userPWD | VARCHAR(100) | NOT NULL | BCrypt 密码哈希（60 字符），测试密码见启动说明 |
| userRole | VARCHAR(20) | NOT NULL DEFAULT '普通工作人员' |  |
| deptId | INT | DEFAULT NULL |  |
| userEmail | VARCHAR(100) | DEFAULT NULL |  |
| registerTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (userId)；UNIQUE KEY uk_user_phone (userPhone)；CONSTRAINT fk_user_dept FOREIGN KEY (deptId) REFERENCES department (deptId) ON DELETE RESTRICT；CONSTRAINT chk_user_role CHECK (userRole IN ('管理员','部门管理员','普通工作人员'))。


### 3. 会议室表（`meeting_room`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| roomId | INT | NOT NULL AUTO_INCREMENT |  |
| roomName | VARCHAR(50) | NOT NULL |  |
| building | VARCHAR(50) | DEFAULT NULL |  |
| floor | VARCHAR(20) | DEFAULT NULL |  |
| capacity | INT | NOT NULL | 可容纳人数 |
| equipment | VARCHAR(200) | DEFAULT NULL | 设备配置，如 投影仪、视频会议 |
| roomStatus | VARCHAR(20) | NOT NULL DEFAULT '可用' | 可用 / 维护中 / 停用 |

键与约束：PRIMARY KEY (roomId)；UNIQUE KEY uk_room_name (roomName)；CONSTRAINT chk_room_capacity CHECK (capacity > 0)；CONSTRAINT chk_room_status CHECK (roomStatus IN ('可用','维护中','停用'))。


### 4. 会议表（核心业务表）（`meeting`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| meetingId | INT | NOT NULL AUTO_INCREMENT |  |
| title | VARCHAR(100) | NOT NULL |  |
| meetingType | VARCHAR(20) | NOT NULL DEFAULT '部门会议' | 全体会议/部门会议/项目会议/培训/客户接待 |
| roomId | INT | NOT NULL |  |
| organizerId | INT | NOT NULL | 发起人 |
| startTime | DATETIME | NOT NULL |  |
| endTime | DATETIME | NOT NULL |  |
| expectNum | INT | NOT NULL DEFAULT 1 | 预计参会人数 |
| meetingStatus | VARCHAR(20) | NOT NULL DEFAULT '待审批' | 待审批/已通过/已驳回/已取消/已结束 |
| remark | VARCHAR(500) | DEFAULT NULL |  |
| createTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (meetingId)；CONSTRAINT fk_meeting_room FOREIGN KEY (roomId) REFERENCES meeting_room (roomId) ON DELETE RESTRICT；CONSTRAINT fk_meeting_organizer FOREIGN KEY (organizerId) REFERENCES users (userId) ON DELETE RESTRICT；CONSTRAINT chk_meeting_time CHECK (endTime > startTime)；CONSTRAINT chk_meeting_num CHECK (expectNum > 0)；CONSTRAINT chk_meeting_status CHECK (meetingStatus IN ('待审批','已通过','已驳回','已取消','已结束'))。


### 5. 参会人员表（`meeting_participant`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| participantId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| userId | INT | NOT NULL |  |
| attendStatus | VARCHAR(20) | NOT NULL DEFAULT '待确认' | 待确认/已确认/已拒绝 |
| checkinTime | DATETIME | DEFAULT NULL |  |

键与约束：PRIMARY KEY (participantId)；UNIQUE KEY uk_part_meeting_user (meetingId, userId)；CONSTRAINT fk_part_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_part_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT；CONSTRAINT chk_attend_status CHECK (attendStatus IN ('待确认','已确认','已拒绝'))。


### 6. 会议资源表（`meeting_resource`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| resourceId | INT | NOT NULL AUTO_INCREMENT |  |
| resourceName | VARCHAR(50) | NOT NULL |  |
| resourceType | VARCHAR(20) | NOT NULL DEFAULT '设备' | 设备/物料/服务 |
| stock | INT | NOT NULL DEFAULT 0 |  |
| resourceStatus | VARCHAR(20) | NOT NULL DEFAULT '可用' | 可用/维护中 |

键与约束：PRIMARY KEY (resourceId)；UNIQUE KEY uk_res_name (resourceName)；CONSTRAINT chk_res_stock CHECK (stock >= 0)；CONSTRAINT chk_res_status CHECK (resourceStatus IN ('可用','维护中'))。


### 7. 资源使用表（会议与资源的多对多）（`meeting_resource_use`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| useId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| resourceId | INT | NOT NULL |  |
| useNum | INT | NOT NULL DEFAULT 1 |  |

键与约束：PRIMARY KEY (useId)；UNIQUE KEY uk_use_meeting_res (meetingId, resourceId)；CONSTRAINT fk_use_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_use_resource FOREIGN KEY (resourceId) REFERENCES meeting_resource (resourceId) ON DELETE RESTRICT；CONSTRAINT chk_use_num CHECK (useNum > 0)。


### 8. 会议纪要表（`meeting_minutes`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| minutesId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| recorderId | INT | NOT NULL |  |
| content | TEXT |  |  |
| submitTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (minutesId)；UNIQUE KEY uk_minutes_meeting (meetingId)；CONSTRAINT fk_minutes_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_minutes_recorder FOREIGN KEY (recorderId) REFERENCES users (userId) ON DELETE RESTRICT。


### 9. 会议通知表（`meeting_notice`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| noticeId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| noticeType | VARCHAR(20) | NOT NULL DEFAULT '会议通知' | 会议通知/变更通知/取消通知 |
| content | VARCHAR(500) | DEFAULT NULL |  |
| sendTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |
| sendStatus | VARCHAR(20) | NOT NULL DEFAULT '已发送' |  |

键与约束：PRIMARY KEY (noticeId)；CONSTRAINT fk_notice_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT chk_notice_type CHECK (noticeType IN ('会议通知','变更通知','取消通知'))。


### 10. 会议反馈表（`meeting_feedback`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| feedbackId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| userId | INT | NOT NULL |  |
| rating | INT | NOT NULL | 评分 1~5 |
| comment | VARCHAR(500) | DEFAULT NULL |  |
| feedbackTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (feedbackId)；UNIQUE KEY uk_feedback_meeting_user (meetingId, userId)；CONSTRAINT fk_feedback_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_feedback_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT；CONSTRAINT chk_rating CHECK (rating BETWEEN 1 AND 5)。


### 11. 审批记录表（新增：完整记录审批流转，区别于普通 CRUD）（`meeting_approval`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| approvalId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| approverId | INT | NOT NULL | 审批人 |
| approvalResult | VARCHAR(20) | NOT NULL | 通过 / 驳回 |
| opinion | VARCHAR(500) | DEFAULT NULL | 审批意见 |
| approveTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (approvalId)；CONSTRAINT fk_approval_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_approval_user FOREIGN KEY (approverId) REFERENCES users (userId) ON DELETE RESTRICT；CONSTRAINT chk_approval_result CHECK (approvalResult IN ('通过','驳回'))。


### 12. 会议签到表（新增：与会人员表分离，支持独立签到流水）（`meeting_checkin`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| checkinId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL |  |
| userId | INT | NOT NULL |  |
| checkinTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |
| checkinType | VARCHAR(20) | NOT NULL DEFAULT '现场签到' | 现场签到/线上签到 |

键与约束：PRIMARY KEY (checkinId)；UNIQUE KEY uk_checkin_meeting_user (meetingId, userId)；CONSTRAINT fk_checkin_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_checkin_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT；CONSTRAINT chk_checkin_type CHECK (checkinType IN ('现场签到','线上签到'))。


### 13. 操作日志表（新增：记录关键业务操作，便于追溯）（`operation_log`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| logId | INT | NOT NULL AUTO_INCREMENT |  |
| userId | INT | DEFAULT NULL |  |
| userName | VARCHAR(50) | DEFAULT NULL |  |
| operation | VARCHAR(50) | NOT NULL | 操作名称，如 创建会议 |
| targetId | INT | DEFAULT NULL | 业务对象编号 |
| detail | VARCHAR(500) | DEFAULT NULL |  |
| operTime | DATETIME | DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (logId)；CONSTRAINT fk_log_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE SET NULL。


### 14. 会议状态日志表（`meeting_status_log`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| statusLogId | INT | NOT NULL AUTO_INCREMENT |  |
| meetingId | INT | NOT NULL | 会议编号 |
| fromStatus | VARCHAR(20) | DEFAULT NULL | 变更前状态，首次提交时为空 |
| toStatus | VARCHAR(20) | NOT NULL | 变更后状态 |
| operatorId | INT | DEFAULT NULL | 处理人编号 |
| operatorName | VARCHAR(50) | NOT NULL | 处理人姓名快照 |
| remark | VARCHAR(500) | DEFAULT NULL | 备注或审批意见 |
| operTime | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 处理时间 |

键与约束：PRIMARY KEY (statusLogId)；CONSTRAINT fk_statuslog_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT fk_statuslog_user FOREIGN KEY (operatorId) REFERENCES users (userId) ON DELETE SET NULL；CONSTRAINT chk_statuslog_to CHECK (toStatus IN ('待审批','已通过','已驳回','已取消','已结束'))；CONSTRAINT chk_statuslog_from CHECK (fromStatus IS NULL OR fromStatus IN ('待审批','已通过','已驳回','已取消','已结束'))。


### 15. 站内消息表（我的消息：参会邀请、审批结果、会议变更等个人通知）（`user_message`）

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| messageId | INT | NOT NULL AUTO_INCREMENT |  |
| userId | INT | NOT NULL | 接收人 |
| meetingId | INT | DEFAULT NULL | 关联会议 |
| messageType | VARCHAR(20) | NOT NULL DEFAULT '系统消息' | 参会邀请/审批结果/会议变更/会议取消/会议结束/系统消息 |
| content | VARCHAR(500) | NOT NULL |  |
| isRead | TINYINT | NOT NULL DEFAULT 0 | 0未读 1已读 |
| createTime | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP |  |

键与约束：PRIMARY KEY (messageId)；CONSTRAINT fk_msg_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE CASCADE；CONSTRAINT fk_msg_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE；CONSTRAINT chk_msg_read CHECK (isRead IN (0, 1))。


## 四、视图

| 视图 | 作用 | 主要联表 |
|---|---|---|
| v_meeting_detail | 会议详情，屏蔽密码字段 | meeting + meeting_room + users + department |
| v_room_usage | 会议室使用次数与通过次数统计 | meeting_room + meeting |
| v_participant_detail | 参会明细，带签到标记 | meeting_participant + meeting + users + meeting_checkin |
| v_approval_detail | 审批明细，带会议标题与审批人姓名 | meeting_approval + meeting + users |

## 五、触发器

| 触发器 | 时机 | 作用 |
|---|---|---|
| tri_meeting_approve | meeting 更新后 | 状态变为已通过时自动插入一条会议通知 |
| tri_meeting_cancel | meeting 更新后 | 状态变为已取消时插入取消通知 |
| tri_checkin_confirm | meeting_checkin 插入后 | 自动把对应参会状态改为已确认并回填签到时间 |
| tri_meeting_delete_log | meeting 删除前 | 写入一条删除操作日志 |

## 六、存储过程

| 过程 | 参数 | 作用 |
|---|---|---|
| proc_dept_month_stat | 部门编号、年、月 | 统计该部门当月的会议数量与各状态数量 |
| proc_room_available | 会议室编号、开始时间、结束时间 | 查询该时段是否冲突，供预约校验复用 |

## 七、索引说明

除主键外，每张表在业务上不能重复的列或组合上建了唯一索引，共 10 个：`uk_dept_name`、`uk_user_phone`、`uk_user_name`、`uk_room_name`、`uk_res_name`、`uk_part_meeting_user`、`uk_use_meeting_res`、`uk_minutes_meeting`、`uk_feedback_meeting_user`、`uk_checkin_meeting_user`。其中 `uk_part_meeting_user`、`uk_use_meeting_res`、`uk_feedback_meeting_user`、`uk_checkin_meeting_user` 是联合唯一约束，同时承担外键查询的索引作用。

另外按查询场景建了 8 个复合索引（均为二级索引）：

| 索引 | 表 | 列 | 用途 |
| --- | --- | --- | --- |
| idx_meeting_room_time | meeting | roomId, startTime, endTime | 预约时按会议室和时段查冲突 |
| idx_meeting_status_time | meeting | meetingStatus, startTime | 会议列表按状态筛选、按时间排序 |
| idx_part_user_meeting | meeting_participant | userId, meetingId | 按用户查参与的会议，支撑普通工作人员的数据隔离 |
| idx_notice_meeting_time | meeting_notice | meetingId, sendTime | 按会议查通知按时间排序 |
| idx_approval_meeting_time | meeting_approval | meetingId, approveTime | 按会议查审批记录 |
| idx_log_user_time | operation_log | userId, operTime | 按操作人查日志、按时间排序 |
| idx_statuslog_meeting_time | meeting_status_log | meetingId, operTime | 会议状态轨迹按时间正序 |
| idx_msg_user_read_time | user_message | userId, isRead, createTime | 个人消息未读数与列表查询 |

数据量不大，索引控制在查询真正用到的列上，避免写操作维护过多索引。会议室时间冲突查询命中 `idx_meeting_room_time`，个人消息未读数命中 `idx_msg_user_read_time`。

## 八、数据范围


总管理员查询不加会议范围条件。部门管理员按发起人所属部门过滤会议、审批记录、参会、签到、通知、纪要和反馈，用户与部门列表也只返回本部门数据。普通工作人员按“本人发起 + 本人参与”过滤，其中参会人员模块只看本人发起的会议。被邀请人确认出席与现场签到在站内消息的参会邀请卡片上完成，对应 `user_message` 表。

## 九、复核方式

在 MySQL 客户端执行 `source database/schema.sql` 与 `source database/seed.sql`，再用 `SHOW TABLES`、`SHOW CREATE VIEW`、`SHOW TRIGGERS` 对照本节清单。表数量应为 15，视图 4 个，触发器 4 个，存储过程 2 个，复合索引 8 个。
