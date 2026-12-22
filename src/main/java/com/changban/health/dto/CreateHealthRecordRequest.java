package com.changban.health.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Only new measurements can be submitted. The server assigns their identifiers. */
public record CreateHealthRecordRequest(
        @Null(message = "新增健康记录不能指定记录编号") Long id,
        @Positive(message = "用户编号无效") Long userId,
        @PastOrPresent(message = "不能记录未来日期") LocalDate recordDate,
        @NotBlank(message = "请选择健康记录类型") String type,
        @Positive(message = "收缩压必须为正数") Integer systolic,
        @Positive(message = "舒张压必须为正数") Integer diastolic,
        @Positive(message = "测量值必须为正数")
        @Digits(integer = 36, fraction = 2, message = "测量值超出范围或超过两位小数") BigDecimal value,
        String unit) {
}
