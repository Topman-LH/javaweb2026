package com.gzu.meeting.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.dto.BatchParticipantDTO;
import com.gzu.meeting.dto.ParticipantDTO;
import com.gzu.meeting.entity.MeetingParticipant;

/** 参会人员业务接口：邀请、确认出席、签到。 */
public interface MeetingParticipantService extends IService<MeetingParticipant> {

    String invite(ParticipantDTO dto, LoginUser user);

    /** 批量邀请：同一场会议一次选择多位用户，已在名单中或不存在的用户自动跳过。 */
    String inviteBatch(BatchParticipantDTO dto, LoginUser user);

    String confirm(Integer id, LoginUser user);

    String checkin(Integer id, LoginUser user);
}
