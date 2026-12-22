package com.changban.health.controller;

import com.changban.common.service.AccessControlService;
import com.changban.health.dto.CreateSpo2LogRequest;
import com.changban.health.entity.Spo2Log;
import com.changban.health.repository.Spo2LogRepository;
import com.changban.health.util.DailyLogInput;
import com.changban.health.util.HealthDateRange;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日血氧 SpO2：按日一条，POST 同一天会更新。
 */
@RestController
@RequestMapping("/api/health/spo2")
@RequiredArgsConstructor
public class Spo2LogController {

    private final Spo2LogRepository spo2LogRepository;
    private final AccessControlService accessControlService;

    @GetMapping("/{userId}")
    public List<Spo2Log> list(
            @PathVariable Long userId,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        accessControlService.checkAccess(userId);
        HealthDateRange dates = HealthDateRange.resolve(range, startDate, endDate);
        return spo2LogRepository.findInRange(userId, dates);
    }

    @PostMapping
    public Spo2Log upsert(@Valid @RequestBody CreateSpo2LogRequest req) {
        accessControlService.checkAccess(req.getUserId());
        LocalDate date = DailyLogInput.dateOrToday(req.getLogDate());
        Spo2Log log = spo2LogRepository.findByUserIdAndLogDate(req.getUserId(), date).orElse(null);
        if (log == null) {
            log = new Spo2Log();
            log.setUserId(req.getUserId());
            log.setLogDate(date);
        }
        log.setSpo2(req.getSpo2());
        log.setNote(DailyLogInput.note(req.getNote()));
        return spo2LogRepository.save(log);
    }
}
