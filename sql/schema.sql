-- ============================================================
-- 会议预约与会务平台 · 数据库结构脚本（空库一次执行）
-- 包含：建库、15 张表、7 个复合索引、4 个视图、4 个触发器和 2 个存储过程
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < schema.sql
-- 然后执行 seed.sql 写入演示数据
-- 字段命名采用驼峰风格，MyBatis-Plus 关闭下划线转驼峰
-- ============================================================
DROP DATABASE IF EXISTS meeting_platform;
CREATE DATABASE meeting_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE meeting_platform;

-- 1. 部门表
CREATE TABLE department (
    deptId      INT           NOT NULL AUTO_INCREMENT,
    deptName    VARCHAR(50)   NOT NULL,
    deptDesc    VARCHAR(200)  DEFAULT NULL,
    createTime  DATETIME      DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (deptId),
    UNIQUE KEY uk_dept_name (deptName)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. 用户表（角色：管理员 / 普通工作人员）
CREATE TABLE users (
    userId      INT           NOT NULL AUTO_INCREMENT,
    userName    VARCHAR(50)   NOT NULL,
    userPhone   VARCHAR(11)   NOT NULL,
    userPWD     VARCHAR(100)  NOT NULL COMMENT 'BCrypt 密码哈希（60 字符），测试密码见启动说明',
    userRole    VARCHAR(20)   NOT NULL DEFAULT '普通工作人员',
    deptId      INT           DEFAULT NULL,
    userEmail   VARCHAR(100)  DEFAULT NULL,
    registerTime DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (userId),
    UNIQUE KEY uk_user_phone (userPhone),
    UNIQUE KEY uk_user_name (userName),
    CONSTRAINT fk_user_dept FOREIGN KEY (deptId) REFERENCES department (deptId) ON DELETE RESTRICT,
    CONSTRAINT chk_user_role CHECK (userRole IN ('管理员','部门管理员','普通工作人员'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. 会议室表
CREATE TABLE meeting_room (
    roomId      INT           NOT NULL AUTO_INCREMENT,
    roomName    VARCHAR(50)   NOT NULL,
    building    VARCHAR(50)   DEFAULT NULL,
    floor       VARCHAR(20)   DEFAULT NULL,
    capacity    INT           NOT NULL COMMENT '可容纳人数',
    equipment   VARCHAR(200)  DEFAULT NULL COMMENT '设备配置，如 投影仪、视频会议',
    roomStatus  VARCHAR(20)   NOT NULL DEFAULT '可用' COMMENT '可用 / 维护中 / 停用',
    PRIMARY KEY (roomId),
    UNIQUE KEY uk_room_name (roomName),
    CONSTRAINT chk_room_capacity CHECK (capacity > 0),
    CONSTRAINT chk_room_status CHECK (roomStatus IN ('可用','维护中','停用'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. 会议表（核心业务表）
CREATE TABLE meeting (
    meetingId    INT          NOT NULL AUTO_INCREMENT,
    title        VARCHAR(100) NOT NULL,
    meetingType  VARCHAR(20)  NOT NULL DEFAULT '部门会议' COMMENT '全体会议/部门会议/项目会议/培训/客户接待',
    roomId       INT          NOT NULL,
    organizerId  INT          NOT NULL COMMENT '发起人',
    startTime    DATETIME     NOT NULL,
    endTime      DATETIME     NOT NULL,
    expectNum    INT          NOT NULL DEFAULT 1 COMMENT '预计参会人数',
    meetingStatus VARCHAR(20) NOT NULL DEFAULT '待审批' COMMENT '待审批/已通过/已驳回/已取消/已结束',
    remark       VARCHAR(500) DEFAULT NULL,
    createTime   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (meetingId),
    CONSTRAINT fk_meeting_room FOREIGN KEY (roomId) REFERENCES meeting_room (roomId) ON DELETE RESTRICT,
    CONSTRAINT fk_meeting_organizer FOREIGN KEY (organizerId) REFERENCES users (userId) ON DELETE RESTRICT,
    CONSTRAINT chk_meeting_time CHECK (endTime > startTime),
    CONSTRAINT chk_meeting_num CHECK (expectNum > 0),
    CONSTRAINT chk_meeting_status CHECK (meetingStatus IN ('待审批','已通过','已驳回','已取消','已结束'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. 参会人员表
CREATE TABLE meeting_participant (
    participantId INT         NOT NULL AUTO_INCREMENT,
    meetingId     INT          NOT NULL,
    userId        INT          NOT NULL,
    attendStatus  VARCHAR(20)  NOT NULL DEFAULT '待确认' COMMENT '待确认/已确认/已拒绝',
    checkinTime   DATETIME     DEFAULT NULL,
    PRIMARY KEY (participantId),
    UNIQUE KEY uk_part_meeting_user (meetingId, userId),
    CONSTRAINT fk_part_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_part_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT,
    CONSTRAINT chk_attend_status CHECK (attendStatus IN ('待确认','已确认','已拒绝'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. 会议资源表
CREATE TABLE meeting_resource (
    resourceId     INT         NOT NULL AUTO_INCREMENT,
    resourceName   VARCHAR(50) NOT NULL,
    resourceType   VARCHAR(20) NOT NULL DEFAULT '设备' COMMENT '设备/物料/服务',
    stock          INT         NOT NULL DEFAULT 0,
    resourceStatus VARCHAR(20) NOT NULL DEFAULT '可用' COMMENT '可用/维护中',
    PRIMARY KEY (resourceId),
    UNIQUE KEY uk_res_name (resourceName),
    CONSTRAINT chk_res_stock CHECK (stock >= 0),
    CONSTRAINT chk_res_status CHECK (resourceStatus IN ('可用','维护中'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. 资源使用表（会议与资源的多对多）
CREATE TABLE meeting_resource_use (
    useId      INT          NOT NULL AUTO_INCREMENT,
    meetingId  INT          NOT NULL,
    resourceId INT          NOT NULL,
    useNum     INT          NOT NULL DEFAULT 1,
    PRIMARY KEY (useId),
    UNIQUE KEY uk_use_meeting_res (meetingId, resourceId),
    CONSTRAINT fk_use_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_use_resource FOREIGN KEY (resourceId) REFERENCES meeting_resource (resourceId) ON DELETE RESTRICT,
    CONSTRAINT chk_use_num CHECK (useNum > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 8. 会议纪要表
CREATE TABLE meeting_minutes (
    minutesId   INT          NOT NULL AUTO_INCREMENT,
    meetingId   INT          NOT NULL,
    recorderId  INT          NOT NULL,
    content     TEXT,
    submitTime  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (minutesId),
    UNIQUE KEY uk_minutes_meeting (meetingId),
    CONSTRAINT fk_minutes_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_minutes_recorder FOREIGN KEY (recorderId) REFERENCES users (userId) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 9. 会议通知表
CREATE TABLE meeting_notice (
    noticeId   INT          NOT NULL AUTO_INCREMENT,
    meetingId  INT          NOT NULL,
    noticeType VARCHAR(20)  NOT NULL DEFAULT '会议通知' COMMENT '会议通知/变更通知/取消通知',
    content    VARCHAR(500) DEFAULT NULL,
    sendTime   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    sendStatus VARCHAR(20)  NOT NULL DEFAULT '已发送',
    PRIMARY KEY (noticeId),
    CONSTRAINT fk_notice_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT chk_notice_type CHECK (noticeType IN ('会议通知','变更通知','取消通知'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 10. 会议反馈表
CREATE TABLE meeting_feedback (
    feedbackId  INT          NOT NULL AUTO_INCREMENT,
    meetingId   INT          NOT NULL,
    userId      INT          NOT NULL,
    rating      INT          NOT NULL COMMENT '评分 1~5',
    comment     VARCHAR(500) DEFAULT NULL,
    feedbackTime DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (feedbackId),
    UNIQUE KEY uk_feedback_meeting_user (meetingId, userId),
    CONSTRAINT fk_feedback_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT,
    CONSTRAINT chk_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 11. 审批记录表（新增：完整记录审批流转，区别于普通 CRUD）
CREATE TABLE meeting_approval (
    approvalId     INT         NOT NULL AUTO_INCREMENT,
    meetingId      INT         NOT NULL,
    approverId     INT         NOT NULL COMMENT '审批人',
    approvalResult VARCHAR(20) NOT NULL COMMENT '通过 / 驳回',
    opinion        VARCHAR(500) DEFAULT NULL COMMENT '审批意见',
    approveTime    DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (approvalId),
    CONSTRAINT fk_approval_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_approval_user FOREIGN KEY (approverId) REFERENCES users (userId) ON DELETE RESTRICT,
    CONSTRAINT chk_approval_result CHECK (approvalResult IN ('通过','驳回'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 12. 会议签到表（新增：与会人员表分离，支持独立签到流水）
CREATE TABLE meeting_checkin (
    checkinId   INT        NOT NULL AUTO_INCREMENT,
    meetingId   INT        NOT NULL,
    userId      INT        NOT NULL,
    checkinTime DATETIME   DEFAULT CURRENT_TIMESTAMP,
    checkinType VARCHAR(20) NOT NULL DEFAULT '现场签到' COMMENT '现场签到/线上签到',
    PRIMARY KEY (checkinId),
    UNIQUE KEY uk_checkin_meeting_user (meetingId, userId),
    CONSTRAINT fk_checkin_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_checkin_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE RESTRICT,
    CONSTRAINT chk_checkin_type CHECK (checkinType IN ('现场签到','线上签到'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 13. 操作日志表（新增：记录关键业务操作，便于追溯）
CREATE TABLE operation_log (
    logId       INT          NOT NULL AUTO_INCREMENT,
    userId      INT          DEFAULT NULL,
    userName    VARCHAR(50)  DEFAULT NULL,
    operation   VARCHAR(50)  NOT NULL COMMENT '操作名称，如 创建会议',
    targetId    INT          DEFAULT NULL COMMENT '业务对象编号',
    detail      VARCHAR(500) DEFAULT NULL,
    operTime    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (logId),
    CONSTRAINT fk_log_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


CREATE TABLE meeting_status_log (
    statusLogId  INT          NOT NULL AUTO_INCREMENT,
    meetingId    INT          NOT NULL COMMENT '会议编号',
    fromStatus   VARCHAR(20)  DEFAULT NULL COMMENT '变更前状态，首次提交时为空',
    toStatus     VARCHAR(20)  NOT NULL COMMENT '变更后状态',
    operatorId   INT          DEFAULT NULL COMMENT '处理人编号',
    operatorName VARCHAR(50)  NOT NULL COMMENT '处理人姓名快照',
    remark       VARCHAR(500) DEFAULT NULL COMMENT '备注或审批意见',
    operTime     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '处理时间',
    PRIMARY KEY (statusLogId),
    CONSTRAINT fk_statuslog_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT fk_statuslog_user FOREIGN KEY (operatorId) REFERENCES users (userId) ON DELETE SET NULL,
    CONSTRAINT chk_statuslog_to CHECK (toStatus IN ('待审批','已通过','已驳回','已取消','已结束')),
    CONSTRAINT chk_statuslog_from CHECK (fromStatus IS NULL OR fromStatus IN ('待审批','已通过','已驳回','已取消','已结束'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- 15. 站内消息表（我的消息：参会邀请、审批结果、会议变更等个人通知）
CREATE TABLE user_message (
    messageId   INT          NOT NULL AUTO_INCREMENT,
    userId      INT          NOT NULL COMMENT '接收人',
    meetingId   INT          DEFAULT NULL COMMENT '关联会议',
    messageType VARCHAR(20)  NOT NULL DEFAULT '系统消息' COMMENT '参会邀请/审批结果/会议变更/会议取消/会议结束/系统消息',
    content     VARCHAR(500) NOT NULL,
    isRead      TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读 1已读',
    createTime  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (messageId),
    CONSTRAINT fk_msg_user FOREIGN KEY (userId) REFERENCES users (userId) ON DELETE CASCADE,
    CONSTRAINT fk_msg_meeting FOREIGN KEY (meetingId) REFERENCES meeting (meetingId) ON DELETE CASCADE,
    CONSTRAINT chk_msg_read CHECK (isRead IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================
-- 复合索引（7 个）：覆盖预约冲突、状态筛选、参会、通知、审批、日志与状态流转查询
-- ============================================================
CREATE INDEX idx_meeting_room_time ON meeting (roomId, startTime, endTime);
CREATE INDEX idx_meeting_status_time ON meeting (meetingStatus, startTime);
CREATE INDEX idx_part_meeting_user ON meeting_participant (meetingId, userId);
CREATE INDEX idx_notice_meeting_time ON meeting_notice (meetingId, sendTime);
CREATE INDEX idx_approval_meeting_time ON meeting_approval (meetingId, approveTime);
CREATE INDEX idx_log_user_time ON operation_log (userId, operTime);
CREATE INDEX idx_statuslog_meeting_time ON meeting_status_log (meetingId, operTime);
CREATE INDEX idx_msg_user_read_time ON user_message (userId, isRead, createTime);

-- ============================================================
-- 视图（4 个）
-- ============================================================
-- 视图一：会议详情视图，联表屏蔽密码等敏感字段
CREATE VIEW v_meeting_detail AS
SELECT m.meetingId, m.title, m.meetingType, m.roomId, r.roomName, r.building, r.capacity,
       m.organizerId, u.userName AS organizerName, d.deptName,
       m.startTime, m.endTime, m.expectNum, m.meetingStatus, m.createTime
FROM meeting m
JOIN meeting_room r ON m.roomId = r.roomId
JOIN users u ON m.organizerId = u.userId
LEFT JOIN department d ON u.deptId = d.deptId;

-- 视图二：会议室使用统计视图
CREATE VIEW v_room_usage AS
SELECT r.roomId, r.roomName, r.capacity,
       COUNT(m.meetingId) AS meetingCount,
       SUM(CASE WHEN m.meetingStatus IN ('已通过','已结束') THEN 1 ELSE 0 END) AS approvedCount
FROM meeting_room r
LEFT JOIN meeting m ON r.roomId = m.roomId
GROUP BY r.roomId, r.roomName, r.capacity;

-- 视图三：参会明细视图（会议与参会人联查，含签到状态）
CREATE VIEW v_participant_detail AS
SELECT p.participantId, p.meetingId, m.title, m.startTime,
       p.userId, u.userName, u.userPhone, u.deptId,
       p.attendStatus, p.checkinTime,
       (c.checkinId IS NOT NULL) AS hasCheckin
FROM meeting_participant p
JOIN meeting m ON p.meetingId = m.meetingId
JOIN users u ON p.userId = u.userId
LEFT JOIN meeting_checkin c ON c.meetingId = p.meetingId AND c.userId = p.userId;

-- 视图四：审批记录视图（联查会议标题与审批人）
CREATE VIEW v_approval_detail AS
SELECT a.approvalId, a.meetingId, m.title,
       a.approverId, u.userName AS approverName,
       a.approvalResult, a.opinion, a.approveTime
FROM meeting_approval a
JOIN meeting m ON a.meetingId = m.meetingId
JOIN users u ON a.approverId = u.userId;

-- ============================================================
-- 触发器（4 个）与存储过程（2 个）
-- ============================================================
DELIMITER $$

-- 触发器一：会议审批通过时自动插入一条通知
DROP TRIGGER IF EXISTS tri_meeting_approve$$
CREATE TRIGGER tri_meeting_approve AFTER UPDATE ON meeting
FOR EACH ROW
BEGIN
    IF NEW.meetingStatus = '已通过' AND OLD.meetingStatus <> '已通过' THEN
        INSERT INTO meeting_notice(meetingId, noticeType, content, sendTime, sendStatus)
        VALUES (NEW.meetingId, '会议通知',
                CONCAT('会议【', NEW.title, '】已审批通过，请各位参会人员按时参加。'),
                NOW(), '已发送');
    END IF;
END$$

-- 触发器二：会议取消时自动插入变更通知
DROP TRIGGER IF EXISTS tri_meeting_cancel$$
CREATE TRIGGER tri_meeting_cancel AFTER UPDATE ON meeting
FOR EACH ROW
BEGIN
    IF NEW.meetingStatus = '已取消' AND OLD.meetingStatus <> '已取消' THEN
        INSERT INTO meeting_notice(meetingId, noticeType, content, sendTime, sendStatus)
        VALUES (NEW.meetingId, '取消通知',
                CONCAT('会议【', NEW.title, '】已取消，原定安排作废。'),
                NOW(), '已发送');
    END IF;
END$$

-- 触发器三：签到时自动把参会状态改为"已确认"（数据一致性维护）
DROP TRIGGER IF EXISTS tri_checkin_confirm$$
CREATE TRIGGER tri_checkin_confirm AFTER INSERT ON meeting_checkin
FOR EACH ROW
BEGIN
    UPDATE meeting_participant
    SET attendStatus = '已确认', checkinTime = NEW.checkinTime
    WHERE meetingId = NEW.meetingId AND userId = NEW.userId;
END$$

-- 触发器四：删除会议时自动记录操作日志（审计用途）
DROP TRIGGER IF EXISTS tri_meeting_delete_log$$
CREATE TRIGGER tri_meeting_delete_log BEFORE DELETE ON meeting
FOR EACH ROW
BEGIN
    INSERT INTO operation_log(userId, userName, operation, targetId, detail, operTime)
    VALUES (OLD.organizerId, NULL, '删除会议', OLD.meetingId,
            CONCAT('删除会议【', OLD.title, '】'), NOW());
END$$

-- 存储过程一：按部门与月份统计会议数量与平均评分
DROP PROCEDURE IF EXISTS proc_dept_month_stat$$
CREATE PROCEDURE proc_dept_month_stat(IN p_deptId INT, IN p_year INT, IN p_month INT)
BEGIN
    SELECT m.meetingId, m.title, m.startTime, m.meetingStatus,
           (SELECT AVG(f.rating) FROM meeting_feedback f WHERE f.meetingId = m.meetingId) AS avgRating
    FROM meeting m
    JOIN users u ON m.organizerId = u.userId
    WHERE (p_deptId IS NULL OR u.deptId = p_deptId)
      AND YEAR(m.startTime) = p_year
      AND MONTH(m.startTime) = p_month
    ORDER BY m.startTime;
END$$

-- 存储过程二：查询某会议室在指定时段的可用状态（0=冲突，1=可用）
DROP PROCEDURE IF EXISTS proc_room_available$$
CREATE PROCEDURE proc_room_available(IN p_roomId INT, IN p_start DATETIME, IN p_end DATETIME)
BEGIN
    SELECT CASE WHEN COUNT(*) > 0 THEN 0 ELSE 1 END AS available,
           COUNT(*) AS conflictCount
    FROM meeting
    WHERE roomId = p_roomId
      AND meetingStatus NOT IN ('已取消','已驳回')
      AND p_start < endTime
      AND p_end   > startTime;
END$$

DELIMITER ;
