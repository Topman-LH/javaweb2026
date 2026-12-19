package com.gzu.meeting.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.gzu.meeting.entity.UserMessage;

/** 站内消息业务接口：发送个人通知、查询未读数与标记已读。 */
public interface UserMessageService extends IService<UserMessage> {

    /** 给指定用户发送一条站内消息；接收人为空时忽略。 */
    void send(Integer userId, Integer meetingId, String messageType, String content);

    /** 当前用户未读消息数。 */
    long unreadCount(Integer userId);

    /** 将本人全部未读消息标为已读，返回更新条数。 */
    int markAllRead(Integer userId);
}
