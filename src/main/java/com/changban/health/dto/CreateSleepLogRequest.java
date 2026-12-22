package com.changban.health.dto;

import com.changban.health.util.DailyLogInput;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateSleepLogRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    /** 默认当天 */
    private LocalDate logDate;

    @NotNull(message = "睡眠时长不能为空")
    @Min(value = 0, message = "时长不能为负")
    @Max(value = 1440, message = "时长过长")
    private Integer sleepMinutes;

    /** 自评 1–5，可不填 */
    @Min(1)
    @Max(5)
    private Integer quality;

    @Min(0)
    @Max(30)
    private Integer wakeTimes;

    @Size(max = DailyLogInput.NOTE_LIMIT, message = "备注过长")
    private String note;
}
