package com.changban.report.service;

import com.changban.report.repository.WeeklyReportRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.weekly.enabled", matchIfMissing = true)
public class WeeklyReportJob {
    private static final Logger LOG = LoggerFactory.getLogger(WeeklyReportJob.class);
    private final WeeklyReportService service;
    private final WeeklyReportRepository reports;

    // Monday publishes the previous week. On restart and subsequent mornings catch up missing issues only.
    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Shanghai")
    @EventListener(ApplicationReadyEvent.class)
    public void generate() {
        catchUp(LocalDateTime.now(WeeklyReportService.ZONE));
    }

    void catchUp(LocalDateTime now) {
        if (now.getDayOfWeek() == DayOfWeek.MONDAY && now.getHour() < 8) return;
        var start = WeeklyReportService.lastCompleteWeek(now.toLocalDate());
        long cursor = 0L;
        while (true) {
            var ids = reports.dueElders(cursor, start, PageRequest.of(0, 100));
            if (ids.isEmpty()) return;
            for (Long id : ids) {
                cursor = id;
                try {
                    service.issue(id, start);
                } catch (RuntimeException ex) {
                    LOG.warn("周报生成失败，下次将自动重试。周一日期为 {}，错误类型为 {}", start,
                            ex.getClass().getSimpleName());
                }
            }
        }
    }
}
