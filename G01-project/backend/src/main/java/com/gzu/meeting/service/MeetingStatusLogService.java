package com.gzu.meeting.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.gzu.meeting.entity.MeetingStatusLog;

import java.util.List;

/** 会议状态变更日志服务。 */
public interface MeetingStatusLogService extends IService<MeetingStatusLog> {

    /** 按时间正序查询某场会议的全部状态变更记录。 */
    List<MeetingStatusLog> listByMeeting(Integer meetingId);
}
