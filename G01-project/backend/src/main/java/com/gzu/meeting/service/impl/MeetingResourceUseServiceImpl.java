package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingResourceUse;
import com.gzu.meeting.mapper.MeetingResourceUseMapper;
import com.gzu.meeting.service.MeetingResourceUseService;
import org.springframework.stereotype.Service;

@Service
public class MeetingResourceUseServiceImpl extends ServiceImpl<MeetingResourceUseMapper, MeetingResourceUse> implements MeetingResourceUseService {
}
