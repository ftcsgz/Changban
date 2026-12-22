package com.changban.health.controller;

import com.changban.common.service.AccessControlService;
import com.changban.health.dto.CreateExerciseLogRequest;
import com.changban.health.entity.ExerciseLog;
import com.changban.health.repository.ExerciseLogRepository;
import com.changban.health.util.DailyLogInput;
import com.changban.health.util.HealthDateRange;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * 步数 / 运动记录：按日一条，POST 时同一天会更新。
 */
@RestController
@RequestMapping("/api/health/exercise")
@RequiredArgsConstructor
public class ExerciseLogController {

    private final ExerciseLogRepository exerciseLogRepository;
    private final AccessControlService accessControlService;

    /**
     * 查询区间内的记录。range=week（默认最近 7 天含今天）或 month（约一月），也可用 startDate+endDate 自选。
     */
    @GetMapping("/{userId}")
    public List<ExerciseLog> list(
            @PathVariable Long userId,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        accessControlService.checkAccess(userId);
        HealthDateRange dates = HealthDateRange.resolve(range, startDate, endDate);
        return exerciseLogRepository.findInRange(userId, dates);
    }

    @PostMapping
    public ExerciseLog upsert(@Valid @RequestBody CreateExerciseLogRequest req) {
        accessControlService.checkAccess(req.getUserId());
        LocalDate date = DailyLogInput.dateOrToday(req.getLogDate());
        ExerciseLog log = exerciseLogRepository.findByUserIdAndLogDate(req.getUserId(), date).orElse(null);
        if (log == null) {
            log = new ExerciseLog();
            log.setUserId(req.getUserId());
            log.setLogDate(date);
        }
        log.setSteps(req.getSteps());
        log.setNote(DailyLogInput.note(req.getNote()));
        return exerciseLogRepository.save(log);
    }
}
