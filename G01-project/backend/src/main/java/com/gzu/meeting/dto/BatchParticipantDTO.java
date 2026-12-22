package com.gzu.meeting.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 批量邀请参会人的请求体：一场会议一次选择多位用户。 */
@Data
public class BatchParticipantDTO {

    @NotNull(message = "会议编号不能为空")
    private Integer meetingId;

    @NotEmpty(message = "请至少选择一位用户")
    private List<Integer> userIds;
}
