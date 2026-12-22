package com.changban.health.dto;

import com.changban.health.util.DailyLogInput;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateWeightLogRequest {

    @NotNull(message = "用户不能为空")
    private Long userId;

    private LocalDate logDate;

    @NotNull(message = "体重不能为空")
    @DecimalMin(value = "20.0", message = "体重过低")
    @DecimalMax(value = "200.0", message = "体重过高")
    private BigDecimal weightKg;

    @Size(max = DailyLogInput.NOTE_LIMIT, message = "备注过长")
    private String note;
}
