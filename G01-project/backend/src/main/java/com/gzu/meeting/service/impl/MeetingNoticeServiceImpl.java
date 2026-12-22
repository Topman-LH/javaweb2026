package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingNotice;
import com.gzu.meeting.mapper.MeetingNoticeMapper;
import com.gzu.meeting.service.MeetingNoticeService;
import org.springframework.stereotype.Service;

@Service
public class MeetingNoticeServiceImpl extends ServiceImpl<MeetingNoticeMapper, MeetingNotice> implements MeetingNoticeService {
}
