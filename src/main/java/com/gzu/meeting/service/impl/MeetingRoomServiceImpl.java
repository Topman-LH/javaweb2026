package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingRoom;
import com.gzu.meeting.mapper.MeetingRoomMapper;
import com.gzu.meeting.service.MeetingRoomService;
import org.springframework.stereotype.Service;

@Service
public class MeetingRoomServiceImpl extends ServiceImpl<MeetingRoomMapper, MeetingRoom> implements MeetingRoomService {
}
