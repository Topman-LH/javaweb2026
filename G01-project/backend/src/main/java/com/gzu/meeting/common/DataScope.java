package com.gzu.meeting.common;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gzu.meeting.entity.Meeting;
import com.gzu.meeting.entity.User;
import com.gzu.meeting.mapper.MeetingMapper;
import com.gzu.meeting.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 数据范围工具。总管理员不受限制（返回 null）；部门管理员只能看本部门发起的会议；
 * 普通工作人员只能看本人发起或本人参与的会议。
 */
@Component
public class DataScope {

    @Autowired
    private MeetingMapper meetingMapper;

    @Autowired
    private UserMapper userMapper;

    public boolean isNormalUser(LoginUser user) {
        return user != null && "普通工作人员".equals(user.getUserRole());
    }

    /** 当前用户发起的会议编号集合（管理员也照常返回，便于调用方自行判断是否使用） */
    public Set<Integer> organizedMeetingIds(LoginUser user) {
        Set<Integer> ids = new HashSet<>();
        if (user == null || user.getUserId() == null) {
            return ids;
        }
        List<Meeting> organized = meetingMapper.selectList(new LambdaQueryWrapper<Meeting>()
                .select(Meeting::getMeetingId)
                .eq(Meeting::getOrganizerId, user.getUserId()));
        for (Meeting m : organized) {
            ids.add(m.getMeetingId());
        }
        return ids;
    }

    /** 本部门成员的用户编号集合（部门管理员的人员隔离边界） */
    public Set<Integer> deptUserIds(LoginUser user) {
        Set<Integer> ids = new HashSet<>();
        if (user == null || user.getDeptId() == null) {
            return ids;
        }
        List<User> members = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getUserId)
                .eq(User::getDeptId, user.getDeptId())
                .ne(User::getUserRole, "管理员"));
        for (User u : members) {
            ids.add(u.getUserId());
        }
        return ids;
    }

    /**
     * 以“人”为维度的数据范围：null 表示不限制。
     * 部门管理员只见本部门成员相关的人员记录；普通工作人员只见本人记录。
     * 用于签到、参会、反馈这类带 userId 的明细，避免看到其他部门的人。
     */
    public Set<Integer> visibleUserIds(LoginUser user) {
        if (user == null) {
            return new HashSet<>();
        }
        if (user.isAdmin()) {
            return null;
        }
        if (user.isDeptAdmin()) {
            return deptUserIds(user);
        }
        Set<Integer> self = new HashSet<>();
        if (user.getUserId() != null) {
            self.add(user.getUserId());
        }
        return self;
    }

    /** 本部门成员发起的会议编号集合 */
    public Set<Integer> deptMeetingIds(LoginUser user) {
        Set<Integer> ids = new HashSet<>();
        if (user == null || user.getDeptId() == null) {
            return ids;
        }
        List<User> members = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getUserId)
                .eq(User::getDeptId, user.getDeptId())
                .ne(User::getUserRole, "管理员"));
        List<Integer> memberIds = new ArrayList<>();
        for (User u : members) {
            memberIds.add(u.getUserId());
        }
        if (memberIds.isEmpty()) {
            return ids;
        }
        List<Meeting> meetings = meetingMapper.selectList(new LambdaQueryWrapper<Meeting>()
                .select(Meeting::getMeetingId)
                .in(Meeting::getOrganizerId, memberIds));
        for (Meeting m : meetings) {
            ids.add(m.getMeetingId());
        }
        return ids;
    }

    /** 可见会议编号集合：null 表示不限制；空集合表示什么都看不到 */
    public Set<Integer> visibleMeetingIds(LoginUser user) {
        if (user == null) {
            return new HashSet<>();
        }
        if (user.isAdmin()) {
            return null;
        }
        if (user.isDeptAdmin()) {
            return deptMeetingIds(user);
        }
        if (isNormalUser(user)) {
            Set<Integer> ids = organizedMeetingIds(user);
            List<Integer> joined = meetingMapper.selectIdsByUser(user.getUserId());
            if (joined != null) {
                ids.addAll(joined);
            }
            return ids;
        }
        return new HashSet<>();
    }

    /** 参会人员列表的管理范围：总管理员不限制，普通工作人员仅本人发起的会议，部门管理员为本部门会议 */
    public Set<Integer> managedMeetingIds(LoginUser user) {
        if (user == null) {
            return new HashSet<>();
        }
        if (user.isAdmin()) {
            return null;
        }
        return user.isDeptAdmin() ? deptMeetingIds(user) : organizedMeetingIds(user);
    }

    public boolean canSeeMeeting(LoginUser user, Integer meetingId) {
        if (user == null) {
            return false;
        }
        if (user.isAdmin()) {
            return true;
        }
        if (meetingId == null) {
            return false;
        }
        return visibleMeetingIds(user).contains(meetingId);
    }

    /** 审批权限：总管理员可审批任意会议；部门管理员只能审批本部门成员发起的会议 */
    public boolean canApproveMeeting(LoginUser user, Meeting meeting) {
        if (user == null || meeting == null) {
            return false;
        }
        if (user.isAdmin()) {
            return true;
        }
        if (user.isDeptAdmin() && user.getDeptId() != null) {
            User organizer = userMapper.selectById(meeting.getOrganizerId());
            return organizer != null && Objects.equals(organizer.getDeptId(), user.getDeptId());
        }
        return false;
    }
}
