package com.changban.medication.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

/** Today's taken status is maintained exclusively by the separate confirmation operation. */
public record SaveReminderRequest(
        @Positive(message = "提醒编号无效") Long id,
        @NotNull(message = "请选择长辈") @Positive(message = "用户编号无效") Long userId,
        @NotBlank(message = "请填写药品名称") @Size(max = 255, message = "药品名称过长") String medicineName,
        @NotNull(message = "请选择提醒时间") LocalTime reminderTime,
        @Size(max = 255, message = "剂量说明过长") String dosage,
        ConfirmReminderRequest expected) {
}
