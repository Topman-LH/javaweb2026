package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingResource;
import com.gzu.meeting.mapper.MeetingResourceMapper;
import com.gzu.meeting.service.MeetingResourceService;
import org.springframework.stereotype.Service;

@Service
public class MeetingResourceServiceImpl extends ServiceImpl<MeetingResourceMapper, MeetingResource> implements MeetingResourceService {
}
