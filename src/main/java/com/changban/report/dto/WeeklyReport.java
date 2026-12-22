package com.changban.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record WeeklyReport(
        Long elderId, LocalDate weekStart, LocalDate weekEnd, LocalDate previousWeek, LocalDate nextWeek,
        LocalDateTime issuedAt, boolean hasData, long checkinDays, int helpCount, long openHelpCount,
        int confirmationCount, long familyConfirmationCount, List<Confirmation> confirmations,
        List<Metric> metrics, int excludedMeasurements) {

    public record Confirmation(LocalDateTime confirmedAt, boolean byFamily, String medicineName,
                               String dosage, LocalTime reminderTime) {}

    public record Point(LocalDate date, BigDecimal value) {}

    public record Metric(String key, String unit, long days, int count, BigDecimal minimum,
                         BigDecimal maximum, BigDecimal average, BigDecimal total,
                         BigDecimal change, List<Point> trend) {}
}
