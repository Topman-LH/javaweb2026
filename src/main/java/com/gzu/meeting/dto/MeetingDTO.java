package com.gzu.meeting.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 创建、编辑会议的请求体；会议状态、发起人、创建时间由服务端决定。 */
@Data
public class MeetingDTO {

    @NotBlank(message = "会议主题不能为空")
    @Size(max = 100, message = "会议主题不能超过 100 个字符")
    private String title;

    @NotBlank(message = "会议类型不能为空")
    private String meetingType;

    @NotNull(message = "会议室不能为空")
    private Integer roomId;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    @NotNull(message = "预计人数不能为空")
    @Min(value = 1, message = "预计人数至少为 1")
    @Max(value = 500, message = "预计人数不能超过 500")
    private Integer expectNum;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
