package com.gzu.meeting.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 邀请参会人的请求体；出席状态由服务端固定为待确认。 */
@Data
public class ParticipantDTO {

    @NotNull(message = "会议编号不能为空")
    private Integer meetingId;

    @NotNull(message = "参会用户不能为空")
    private Integer userId;
}
