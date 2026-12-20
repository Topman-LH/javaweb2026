package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingStatusLog;
import com.gzu.meeting.mapper.MeetingStatusLogMapper;
import com.gzu.meeting.service.MeetingStatusLogService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MeetingStatusLogServiceImpl extends ServiceImpl<MeetingStatusLogMapper, MeetingStatusLog>
        implements MeetingStatusLogService {

    @Override
    public List<MeetingStatusLog> listByMeeting(Integer meetingId) {
        return list(new LambdaQueryWrapper<MeetingStatusLog>()
                .eq(MeetingStatusLog::getMeetingId, meetingId)
                .orderByAsc(MeetingStatusLog::getStatusLogId));
    }
}
