package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.UserMessage;
import com.gzu.meeting.mapper.UserMessageMapper;
import com.gzu.meeting.service.UserMessageService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class UserMessageServiceImpl extends ServiceImpl<UserMessageMapper, UserMessage> implements UserMessageService {

    @Override
    public void send(Integer userId, Integer meetingId, String messageType, String content) {
        if (userId == null || content == null || content.isBlank()) {
            return;
        }
        UserMessage msg = new UserMessage();
        msg.setUserId(userId);
        msg.setMeetingId(meetingId);
        msg.setMessageType(messageType);
        msg.setContent(content);
        msg.setIsRead(0);
        msg.setCreateTime(LocalDateTime.now());
        save(msg);
    }

    @Override
    public long unreadCount(Integer userId) {
        if (userId == null) {
            return 0;
        }
        return count(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserMessage>()
                .eq(UserMessage::getUserId, userId)
                .eq(UserMessage::getIsRead, 0));
    }

    @Override
    public int markAllRead(Integer userId) {
        if (userId == null) {
            return 0;
        }
        return baseMapper.update(null, new LambdaUpdateWrapper<UserMessage>()
                .eq(UserMessage::getUserId, userId)
                .eq(UserMessage::getIsRead, 0)
                .set(UserMessage::getIsRead, 1));
    }
}
