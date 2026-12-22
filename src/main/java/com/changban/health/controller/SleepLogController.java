package com.changban.health.controller;

import com.changban.common.service.AccessControlService;
import com.changban.health.dto.CreateSleepLogRequest;
import com.changban.health.entity.SleepLog;
import com.changban.health.repository.SleepLogRepository;
import com.changban.health.util.DailyLogInput;
import com.changban.health.util.HealthDateRange;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日睡眠记录：按日一条，POST 同一天会更新。
 */
@RestController
@RequestMapping("/api/health/sleep")
@RequiredArgsConstructor
public class SleepLogController {

    private final SleepLogRepository sleepLogRepository;
    private final AccessControlService accessControlService;

    @GetMapping("/{userId}")
    public List<SleepLog> list(
            @PathVariable Long userId,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        accessControlService.checkAccess(userId);
        HealthDateRange dates = HealthDateRange.resolve(range, startDate, endDate);
        return sleepLogRepository.findInRange(userId, dates);
    }

    @PostMapping
    public SleepLog upsert(@Valid @RequestBody CreateSleepLogRequest req) {
        accessControlService.checkAccess(req.getUserId());
        LocalDate date = DailyLogInput.dateOrToday(req.getLogDate());
        Integer quality = req.getQuality();
        if (quality != null && (quality < 1 || quality > 5)) {
            quality = null;
        }
        Integer wakeTimes = req.getWakeTimes();
        if (wakeTimes != null && wakeTimes < 0) {
            wakeTimes = null;
        }

        SleepLog log = sleepLogRepository.findByUserIdAndLogDate(req.getUserId(), date).orElse(null);
        if (log == null) {
            log = new SleepLog();
            log.setUserId(req.getUserId());
            log.setLogDate(date);
        }
        log.setSleepMinutes(req.getSleepMinutes());
        log.setQuality(quality);
        log.setWakeTimes(wakeTimes);
        log.setNote(DailyLogInput.note(req.getNote()));
        return sleepLogRepository.save(log);
    }
}
