package com.changban.health.dto;

import com.changban.health.util.DailyLogInput;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateExerciseLogRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    /** 默认当天 */
    private LocalDate logDate;

    @NotNull(message = "步数不能为空")
    @Min(value = 0, message = "步数不能为负")
    @Max(value = 100000, message = "步数过大")
    private Integer steps;

    @Size(max = DailyLogInput.NOTE_LIMIT, message = "备注过长")
    private String note;
}
