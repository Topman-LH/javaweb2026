package com.gzu.meeting.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.gzu.meeting.common.BusinessException;
import com.gzu.meeting.common.DataScope;
import com.gzu.meeting.common.LoginUser;
import com.gzu.meeting.dto.MeetingDTO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.MeetingApproval;
import com.gzu.meeting.entity.MeetingParticipant;
import com.gzu.meeting.entity.MeetingRoom;
import com.gzu.meeting.entity.MeetingStatusLog;
import com.gzu.meeting.entity.OperationLog;
import com.gzu.meeting.mapper.MeetingMapper;
import com.gzu.meeting.mapper.MeetingParticipantMapper;
import com.gzu.meeting.service.UserMessageService;
import com.gzu.meeting.service.MeetingApprovalService;
import com.gzu.meeting.service.MeetingRoomService;
import com.gzu.meeting.service.MeetingService;
import com.gzu.meeting.service.MeetingStatusLogService;
import com.gzu.meeting.service.OperationLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * 会议业务实现：容量校验、时间冲突检测、状态流转与日志在同一事务内完成。
 * 预约和改期先对会议室行加锁（SELECT ... FOR UPDATE），避免并发请求同时通过冲突检测。
 */
@Service
public class MeetingServiceImpl extends ServiceImpl<MeetingMapper, Meeting> implements MeetingService {

    private static final Logger log = LoggerFactory.getLogger(MeetingServiceImpl.class);

    @Autowired
    private MeetingRoomService roomService;

    @Autowired
    private MeetingApprovalService approvalService;

    @Autowired
    private OperationLogService logService;

    @Autowired
    private MeetingStatusLogService statusLogService;

    @Autowired
    private UserMessageService messageService;

    @Autowired
    private MeetingParticipantMapper participantMapper;

    @Autowired
    private DataScope dataScope;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createMeeting(MeetingDTO dto, LoginUser user) {
        if (user == null) {
            throw new BusinessException(401, "未登录，不能发起会议");
        }
        if (user.isMeetingAdmin()) {
            throw new BusinessException(403, "管理员为独立管理岗位，不参与预约会议，请使用普通工作人员账号发起");
        }
        Meeting meeting = new Meeting();
        applyDto(dto, meeting);
        validateBusiness(meeting, null);

        // 状态、发起人、创建时间全部由服务端决定，不采信客户端传值
        meeting.setOrganizerId(user.getUserId());
        meeting.setMeetingStatus("待审批");
        meeting.setCreateTime(LocalDateTime.now());
        save(meeting);

        writeStatusLog(meeting.getMeetingId(), null, "待审批", user, "发起会议预约");
        writeLog(user, "创建会议", meeting.getMeetingId(), "创建会议【" + meeting.getTitle() + "】");
        log.info("用户 {} 创建会议 {}，状态：待审批", user.getUserId(), meeting.getMeetingId());
        return "会议预约提交成功，等待审批";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String updateMeeting(Integer id, MeetingDTO dto, LoginUser user) {
        Meeting old = getById(id);
        if (old == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (!"待审批".equals(old.getMeetingStatus())) {
            throw new BusinessException(400, "只有待审批状态的会议可以修改");
        }
        if (user == null || !Objects.equals(user.getUserId(), old.getOrganizerId())) {
            throw new BusinessException(403, "只能修改本人发起的会议");
        }
        applyDto(dto, old);
        validateBusiness(old, id);
        // 状态与创建时间保持不变
        old.setMeetingStatus("待审批");
        updateById(old);
        writeLog(user, "修改会议", id, "修改会议【" + old.getTitle() + "】");
        return "会议已更新";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String approveMeeting(Integer id, String result, String opinion, LoginUser user) {
        if (user == null || !user.isMeetingAdmin()) {
            throw new BusinessException(403, "只有管理岗位可以审批会议");
        }
        Meeting m = getById(id);
        if (m == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (!dataScope.canApproveMeeting(user, m)) {
            throw new BusinessException(403, "部门管理员只能审批本部门成员发起的会议");
        }
        if (!"待审批".equals(m.getMeetingStatus())) {
            throw new BusinessException(400, "只有待审批的会议可以审批");
        }
        if (!m.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException(400, "会议开始时间已过，不能审批");
        }
        String targetStatus = "通过".equals(result) ? "已通过" : "已驳回";
        // 审批通过前复检会议室冲突：待审批期间可能有其他会议占用了同一时段
        if ("已通过".equals(targetStatus)) {
            int conflict = baseMapper.countConflict(m.getRoomId(), m.getStartTime(), m.getEndTime(), id);
            if (conflict > 0) {
                throw new BusinessException(400, "该会议室在所选时间段已安排其他会议，请让发起人改选时间或会议室后再审批");
            }
        }
        m.setMeetingStatus(targetStatus);
        updateById(m);

        MeetingApproval approval = new MeetingApproval();
        approval.setMeetingId(id);
        approval.setApproverId(user.getUserId());
        approval.setApprovalResult(result);
        approval.setOpinion(StringUtils.hasText(opinion) ? opinion.trim() : null);
        approval.setApproveTime(LocalDateTime.now());
        approvalService.save(approval);

        writeStatusLog(id, "待审批", targetStatus, user,
                StringUtils.hasText(opinion) ? opinion.trim() : "审批" + result);
        writeLog(user, "审批" + result, id, "审批会议【" + m.getTitle() + "】：" + result);
        String tip = StringUtils.hasText(opinion) ? "，审批意见：" + opinion.trim() : "";
        if ("已通过".equals(targetStatus)) {
            messageService.send(m.getOrganizerId(), id, "审批结果",
                    "您发起的会议《" + m.getTitle() + "》已审批通过，请按时召开。");
        } else {
            messageService.send(m.getOrganizerId(), id, "审批结果",
                    "您发起的会议《" + m.getTitle() + "》未通过审批" + tip + "。");
        }
        log.info("审批人 {} 处理会议 {}，结果：{}", user.getUserId(), id, targetStatus);
        return "审批" + result + "成功";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancelMeeting(Integer id, LoginUser user) {
        Meeting m = getById(id);
        if (m == null) {
            throw new BusinessException(404, "会议不存在");
        }
        String oldStatus = m.getMeetingStatus();
        if ("已结束".equals(oldStatus) || "已取消".equals(oldStatus)) {
            throw new BusinessException(400, "该会议已结束或已取消，不能再次取消");
        }
        if (!"待审批".equals(oldStatus) && !"已通过".equals(oldStatus)) {
            throw new BusinessException(400, "只有待审批或已通过的会议可以取消");
        }
        if (!canOperate(user, m.getOrganizerId())) {
            throw new BusinessException(403, "只能取消本人发起的会议");
        }
        m.setMeetingStatus("已取消");
        updateById(m);
        writeStatusLog(id, oldStatus, "已取消", user, "取消会议");
        writeLog(user, "取消会议", id, "取消会议【" + m.getTitle() + "】");
        notifyParticipants(id, "会议取消", "您参与的会议《" + m.getTitle() + "》已取消，原定于 "
                + m.getStartTime().format(TIME_FMT) + " 的安排作废。");
        log.info("用户 {} 取消会议 {}", user.getUserId(), id);
        return "会议已取消，已通知参会人员";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String finishMeeting(Integer id, LoginUser user) {
        Meeting m = getById(id);
        if (m == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (!"已通过".equals(m.getMeetingStatus())) {
            throw new BusinessException(400, "只有已通过的会议可以结束");
        }
        if (!canOperate(user, m.getOrganizerId())) {
            throw new BusinessException(403, "只能结束本人发起的会议");
        }
        m.setMeetingStatus("已结束");
        updateById(m);
        writeStatusLog(id, "已通过", "已结束", user, "会议结束");
        writeLog(user, "结束会议", id, "结束会议【" + m.getTitle() + "】");
        notifyParticipants(id, "会议结束", "会议《" + m.getTitle() + "》已结束，欢迎前往「会议反馈」提交评价。");
        log.info("用户 {} 结束会议 {}", user.getUserId(), id);
        return "会议已结束";
    }

    /**
     * 过期会议自动流转：已通过且结束时间已过 -> 已结束；待审批且开始时间已过 -> 已驳回。
     * 由定时任务与查询接口共同触发，保证列表、日历和统计中的状态始终与当前时间一致。
     */
    @Override
    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    @Transactional(rollbackFor = Exception.class)
    public int syncExpiredMeetings() {
        LocalDateTime now = LocalDateTime.now();
        int changed = 0;
        List<Meeting> approvedExpired = list(new LambdaQueryWrapper<Meeting>()
                .eq(Meeting::getMeetingStatus, "已通过")
                .le(Meeting::getEndTime, now));
        for (Meeting m : approvedExpired) {
            m.setMeetingStatus("已结束");
            updateById(m);
            writeStatusLog(m.getMeetingId(), "已通过", "已结束", null, "会议结束时间已过，系统自动结束");
            changed++;
        }
        List<Meeting> pendingExpired = list(new LambdaQueryWrapper<Meeting>()
                .eq(Meeting::getMeetingStatus, "待审批")
                .le(Meeting::getStartTime, now));
        for (Meeting m : pendingExpired) {
            m.setMeetingStatus("已驳回");
            updateById(m);
            writeStatusLog(m.getMeetingId(), "待审批", "已驳回", null, "会议开始时间已过仍未审批，系统自动关闭");
            messageService.send(m.getOrganizerId(), m.getMeetingId(), "系统消息",
                    "您发起的会议《" + m.getTitle() + "》因开始时间已过仍未审批，系统已自动关闭，请重新预约。");
            changed++;
        }
        if (changed > 0) {
            log.info("过期会议自动流转 {} 场（已结束 {} 场，自动关闭 {} 场）",
                    changed, approvedExpired.size(), pendingExpired.size());
        }
        return changed;
    }

    /** 给会议的全部参会人发送站内消息 */
    private void notifyParticipants(Integer meetingId, String messageType, String content) {
        List<MeetingParticipant> participants = participantMapper.selectList(
                new LambdaQueryWrapper<MeetingParticipant>().eq(MeetingParticipant::getMeetingId, meetingId));
        if (participants == null) {
            return;
        }
        for (MeetingParticipant p : participants) {
            messageService.send(p.getUserId(), meetingId, messageType, content);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeMeeting(Integer id, LoginUser user) {
        Meeting m = getById(id);
        if (m == null) {
            throw new BusinessException(404, "会议不存在");
        }
        if (!canOperate(user, m.getOrganizerId())) {
            throw new BusinessException(403, "只能删除本人发起的会议");
        }
        removeById(id);
    }

    /** DTO -> 实体；会议编号、状态等由服务端控制，不从这里赋值 */
    private void applyDto(MeetingDTO dto, Meeting m) {
        m.setTitle(dto.getTitle());
        m.setMeetingType(dto.getMeetingType());
        m.setRoomId(dto.getRoomId());
        m.setStartTime(dto.getStartTime());
        m.setEndTime(dto.getEndTime());
        m.setExpectNum(dto.getExpectNum());
        m.setRemark(dto.getRemark());
    }

    /**
     * 会议室可用状态、时间先后、容量、时间冲突四重业务校验，不通过抛 BusinessException。
     * 先对会议室行加锁，再检测冲突：同一会议室的并发预约排队执行，后到的事务能看到先提交的预约。
     */
    private void validateBusiness(Meeting m, Integer excludeId) {
        Integer lockedRoomId = baseMapper.lockRoomForUpdate(m.getRoomId());
        if (lockedRoomId == null) {
            throw new BusinessException(400, "会议室不存在");
        }
        MeetingRoom room = roomService.getById(m.getRoomId());
        if (room == null) {
            throw new BusinessException(400, "会议室不存在");
        }
        if (!"可用".equals(room.getRoomStatus())) {
            throw new BusinessException(400, "该会议室当前不可预约");
        }
        if (!m.getEndTime().isAfter(m.getStartTime())) {
            throw new BusinessException(400, "结束时间必须晚于开始时间");
        }
        if (m.getExpectNum() > room.getCapacity()) {
            throw new BusinessException(400,
                    "预计人数 " + m.getExpectNum() + " 超过会议室容量 " + room.getCapacity());
        }
        int conflict = baseMapper.countConflict(m.getRoomId(), m.getStartTime(), m.getEndTime(), excludeId);
        if (conflict > 0) {
            throw new BusinessException(400, "该会议室在所选时间段已被预约，请改选时间或会议室");
        }
        if (!m.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException(400, "开始时间必须晚于当前时间，不能预约已过去的时段");
        }
    }

    @Override
    public String checkConflict(Integer roomId, LocalDateTime startTime, LocalDateTime endTime, Integer excludeId) {
        if (roomId == null || startTime == null || endTime == null) {
            return null;
        }
        MeetingRoom room = roomService.getById(roomId);
        if (room == null) {
            return "会议室不存在";
        }
        if (!"可用".equals(room.getRoomStatus())) {
            return "该会议室当前不可预约";
        }
        if (!endTime.isAfter(startTime)) {
            return "结束时间必须晚于开始时间";
        }
        if (!startTime.isAfter(LocalDateTime.now())) {
            return "开始时间必须晚于当前时间，不能预约已过去的时段";
        }
        int conflict = baseMapper.countConflict(roomId, startTime, endTime, excludeId);
        return conflict > 0 ? "该会议室在所选时间段已被预约，请改选时间或会议室" : null;
    }

    /** 总管理员可操作任意会议，部门管理员只能审批不能改期取消，普通工作人员只能操作本人发起的会议 */
    private boolean canOperate(LoginUser user, Integer organizerId) {
        return user != null && (user.isAdmin() || Objects.equals(user.getUserId(), organizerId));
    }

    private void writeLog(LoginUser user, String operation, Integer targetId, String detail) {
        OperationLog log = new OperationLog();
        log.setUserId(user == null ? null : user.getUserId());
        log.setUserName(user == null ? "匿名" : user.getUserName());
        log.setOperation(operation);
        log.setTargetId(targetId);
        log.setDetail(detail);
        log.setOperTime(LocalDateTime.now());
        logService.save(log);
    }

    /** 每次状态变更写一条状态日志：处理人、时间、备注齐全，与业务更新处于同一事务。 */
    private void writeStatusLog(Integer meetingId, String fromStatus, String toStatus,
                                LoginUser user, String remark) {
        MeetingStatusLog statusLog = new MeetingStatusLog();
        statusLog.setMeetingId(meetingId);
        statusLog.setFromStatus(fromStatus);
        statusLog.setToStatus(toStatus);
        statusLog.setOperatorId(user == null ? null : user.getUserId());
        statusLog.setOperatorName(user == null ? "系统" : user.getUserName());
        statusLog.setRemark(remark);
        statusLog.setOperTime(LocalDateTime.now());
        statusLogService.save(statusLog);
    }
}
