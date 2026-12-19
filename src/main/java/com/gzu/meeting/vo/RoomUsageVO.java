package com.gzu.meeting.vo;

import lombok.Data;

/** 会议室使用统计视图：对应 v_room_usage。 */
@Data
public class RoomUsageVO {

    private Integer roomId;
    private String roomName;
    private Integer capacity;
    private Integer meetingCount;
    private Integer approvedCount;
}
