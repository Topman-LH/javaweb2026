package com.gzu.meeting.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 提交会议反馈的请求体；评分限定 1 到 5。 */
@Data
public class FeedbackDTO {

    @NotNull(message = "会议编号不能为空")
    private Integer meetingId;

    @NotNull(message = "反馈人不能为空")
    private Integer userId;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分最低为 1")
    @Max(value = 5, message = "评分最高为 5")
    private Integer rating;

    @Size(max = 300, message = "反馈意见不能超过 300 个字符")
    private String comment;
}
