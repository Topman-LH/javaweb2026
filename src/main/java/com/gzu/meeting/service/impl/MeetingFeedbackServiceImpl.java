package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingFeedback;
import com.gzu.meeting.mapper.MeetingFeedbackMapper;
import com.gzu.meeting.service.MeetingFeedbackService;
import org.springframework.stereotype.Service;

@Service
public class MeetingFeedbackServiceImpl extends ServiceImpl<MeetingFeedbackMapper, MeetingFeedback> implements MeetingFeedbackService {
}
