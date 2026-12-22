package com.changban.medication.dto;

import java.time.LocalTime;

/** Values displayed in the confirmation dialog. They never overwrite the stored reminder. */
public record ConfirmReminderRequest(String medicineName, String dosage, LocalTime reminderTime) {
}
