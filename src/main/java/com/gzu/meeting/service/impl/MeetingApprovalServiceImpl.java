package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.entity.MeetingApproval;
import com.gzu.meeting.mapper.MeetingApprovalMapper;
import com.gzu.meeting.service.MeetingApprovalService;
import org.springframework.stereotype.Service;

/** 审批记录服务实现。 */
@Service
public class MeetingApprovalServiceImpl extends ServiceImpl<MeetingApprovalMapper, MeetingApproval> implements MeetingApprovalService {
}
