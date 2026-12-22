package com.changban.health.util;

import java.time.LocalDate;

/** Inclusive date window shared by measurements and daily life records. */
public record HealthDateRange(LocalDate start, LocalDate end) {

    public static HealthDateRange resolve(String range, String startDate, String endDate) {
        LocalDate today = LocalDate.now();
        boolean hasStart = startDate != null && !startDate.isBlank();
        boolean hasEnd = endDate != null && !endDate.isBlank();
        if (hasStart != hasEnd) {
            throw new IllegalArgumentException("请同时选择开始和结束日期");
        }
        if (hasStart) {
            LocalDate start = LocalDate.parse(startDate.trim());
            LocalDate end = LocalDate.parse(endDate.trim());
            if (start.isAfter(end)) {
                LocalDate temp = start;
                start = end;
                end = temp;
            }
            if (start.isAfter(today)) {
                throw new IllegalArgumentException("开始日期不能晚于今天");
            }
            if (end.isAfter(today)) {
                end = today;
            }
            if (start.isBefore(end.minusDays(365))) {
                start = end.minusDays(365);
            }
            return new HealthDateRange(start, end);
        }
        if (range == null || range.isBlank() || "week".equalsIgnoreCase(range)) {
            return new HealthDateRange(today.minusDays(6), today);
        }
        if ("month".equalsIgnoreCase(range)) {
            return new HealthDateRange(today.minusMonths(1), today);
        }
        throw new IllegalArgumentException("请选择周、月或自定义日期范围");
    }
}
