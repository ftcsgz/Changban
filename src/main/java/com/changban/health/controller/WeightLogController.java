package com.changban.health.controller;

import com.changban.common.service.AccessControlService;
import com.changban.health.dto.CreateWeightLogRequest;
import com.changban.health.entity.WeightLog;
import com.changban.health.repository.WeightLogRepository;
import com.changban.health.util.DailyLogInput;
import com.changban.health.util.HealthDateRange;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日体重记录：按日一条，POST 同一天会更新。
 */
@RestController
@RequestMapping("/api/health/weight")
@RequiredArgsConstructor
public class WeightLogController {

    private final WeightLogRepository weightLogRepository;
    private final AccessControlService accessControlService;

    @GetMapping("/{userId}")
    public List<WeightLog> list(
            @PathVariable Long userId,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        accessControlService.checkAccess(userId);
        HealthDateRange dates = HealthDateRange.resolve(range, startDate, endDate);
        return weightLogRepository.findInRange(userId, dates);
    }

    @PostMapping
    public WeightLog upsert(@Valid @RequestBody CreateWeightLogRequest req) {
        accessControlService.checkAccess(req.getUserId());
        LocalDate date = DailyLogInput.dateOrToday(req.getLogDate());
        WeightLog log = weightLogRepository.findByUserIdAndLogDate(req.getUserId(), date).orElse(null);
        if (log == null) {
            log = new WeightLog();
            log.setUserId(req.getUserId());
            log.setLogDate(date);
        }
        log.setWeightKg(req.getWeightKg());
        log.setNote(DailyLogInput.note(req.getNote()));
        return weightLogRepository.save(log);
    }
}
