package com.changban.report.controller;

import com.changban.report.dto.WeeklyReport;
import com.changban.report.service.WeeklyReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class WeeklyReportController {
    private final WeeklyReportService reports;

    @GetMapping("/api/health/weekly/{elderId}")
    public WeeklyReport weekly(@PathVariable Long elderId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return reports.read(elderId, weekStart);
    }
}
