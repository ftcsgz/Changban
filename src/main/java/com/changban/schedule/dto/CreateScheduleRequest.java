package com.changban.schedule.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class CreateScheduleRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    /** 默认当天（服务端可再填） */
    private LocalDate scheduleDate;

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题过长")
    private String title;

    /** 可选；不传表示全天 */
    private LocalTime scheduledTime;
}
