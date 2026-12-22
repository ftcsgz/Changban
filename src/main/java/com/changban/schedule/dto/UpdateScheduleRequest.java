package com.changban.schedule.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/** 部分更新：仅非空字段写入 */
@Data
public class UpdateScheduleRequest {

    @Size(max = 200, message = "标题过长")
    @Pattern(regexp = "(?s).*\\S.*", message = "日程标题不能为空")
    private String title;

    private LocalDate scheduleDate;

    private LocalTime scheduledTime;

    /** 为 true 时清空具体时刻（变为全天） */
    private Boolean clearScheduledTime;

    private Boolean completed;
}
