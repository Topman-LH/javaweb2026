package com.gzu.meeting.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 站内消息实体，对应表 user_message：参会邀请、审批结果、会议变更等个人通知。 */
@Data
@TableName("user_message")
public class UserMessage {

    @TableId(value = "messageId", type = IdType.AUTO)
    private Integer messageId;

    @TableField("userId")
    private Integer userId;

    @TableField("meetingId")
    private Integer meetingId;

    @TableField("messageType")
    private String messageType;

    @TableField("content")
    private String content;

    /** 0 未读，1 已读 */
    @TableField("isRead")
    private Integer isRead;

    @TableField("createTime")
    private LocalDateTime createTime;

    /* ---------- 以下字段仅用于「我的消息」列表展示与参会邀请处理，不对应数据库列 ---------- */
    /** 参会邀请对应的参会记录编号（仅参会邀请消息有值） */
    @TableField(exist = false)
    private Integer participantId;

    /** 本人参会状态：待确认/已确认/已拒绝 */
    @TableField(exist = false)
    private String attendStatus;

    /** 本人签到时间 */
    @TableField(exist = false)
    private LocalDateTime checkinTime;

    /** 关联会议当前状态 */
    @TableField(exist = false)
    private String meetingStatus;

    /** 关联会议主题 */
    @TableField(exist = false)
    private String meetingTitle;
}
