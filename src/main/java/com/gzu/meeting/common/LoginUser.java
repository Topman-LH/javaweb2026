package com.gzu.meeting.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 当前登录用户信息，由 JWT 载荷还原后放入 CurrentUserContext。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Integer userId;
    private String userName;
    private String userRole;
    private Integer deptId;

    public boolean isAdmin() {
        return "管理员".equals(userRole);
    }

    public boolean isDeptAdmin() {
        return "部门管理员".equals(userRole);
    }

    /** 管理岗位：总管理员审批全部会议，部门管理员只审批本部门会议。 */
    public boolean isMeetingAdmin() {
        return isAdmin() || isDeptAdmin();
    }
}
