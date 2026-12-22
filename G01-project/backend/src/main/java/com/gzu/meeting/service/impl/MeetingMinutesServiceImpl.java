package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingMinutes;
import com.gzu.meeting.mapper.MeetingMinutesMapper;
import com.gzu.meeting.service.MeetingMinutesService;
import org.springframework.stereotype.Service;

@Service
public class MeetingMinutesServiceImpl extends ServiceImpl<MeetingMinutesMapper, MeetingMinutes> implements MeetingMinutesService {
}
