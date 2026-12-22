package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingCheckin;
import com.gzu.meeting.mapper.MeetingCheckinMapper;
import com.gzu.meeting.service.MeetingCheckinService;
import org.springframework.stereotype.Service;

/** 签到记录服务实现。 */
@Service
public class MeetingCheckinServiceImpl extends ServiceImpl<MeetingCheckinMapper, MeetingCheckin> implements MeetingCheckinService {
}
