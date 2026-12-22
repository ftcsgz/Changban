package com.changban.health.dto;

import com.changban.health.util.DailyLogInput;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateSpo2LogRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    private LocalDate logDate;

    @NotNull(message = "血氧不能为空")
    @Min(70)
    @Max(100)
    private Integer spo2;

    @Size(max = DailyLogInput.NOTE_LIMIT, message = "备注过长")
    private String note;
}
