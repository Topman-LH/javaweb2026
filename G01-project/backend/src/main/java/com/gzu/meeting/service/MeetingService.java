package com.gzu.meeting.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.dto.MeetingDTO;
import com.gzu.meeting.entity.Meeting;

import java.time.LocalDateTime;

/** 会议业务接口：预约校验、审批流转、取消与删除。 */
public interface MeetingService extends IService<Meeting> {

    String createMeeting(MeetingDTO dto, LoginUser user);

    String updateMeeting(Integer id, MeetingDTO dto, LoginUser user);

    String approveMeeting(Integer id, String result, String opinion, LoginUser user);

    String cancelMeeting(Integer id, LoginUser user);

    /** 结束会议：只有已通过的会议可以结束，并写入状态变更日志。 */
    String finishMeeting(Integer id, LoginUser user);

    void removeMeeting(Integer id, LoginUser user);

    /** 预约前预检：返回冲突提示，可用时返回 null。excludeId 为编辑时排除自身。 */
    String checkConflict(Integer roomId, LocalDateTime startTime, LocalDateTime endTime, Integer excludeId);

    /** 过期会议自动流转：已通过到期转已结束，待审批开始时间已过转已驳回；返回变更条数。 */
    int syncExpiredMeetings();
}
