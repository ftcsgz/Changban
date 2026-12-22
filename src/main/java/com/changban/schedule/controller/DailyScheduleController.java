package com.changban.schedule.controller;

import com.changban.schedule.dto.CreateScheduleRequest;
import com.changban.schedule.dto.UpdateScheduleRequest;
import com.changban.schedule.entity.DailySchedule;
import com.changban.schedule.service.DailyScheduleService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 长辈日程：长辈本人与已绑定子女可读写（按 userId 归属长辈账号）。
 */
@RestController
@RequestMapping("/api/schedules")
public class DailyScheduleController {

    private final DailyScheduleService dailyScheduleService;

    public DailyScheduleController(DailyScheduleService dailyScheduleService) {
        this.dailyScheduleService = dailyScheduleService;
    }

    /**
     * 查询某日日程，默认当天。示例：GET /api/schedules/1?date=2026-04-05
     */
    @GetMapping("/{userId}")
    public List<DailySchedule> listByDay(
            @PathVariable Long userId,
            @RequestParam(required = false) LocalDate date) {
        return dailyScheduleService.listByDay(userId, date);
    }

    /** 今日日程快捷入口 */
    @GetMapping("/today/{userId}")
    public List<DailySchedule> listToday(@PathVariable Long userId) {
        return dailyScheduleService.listToday(userId);
    }

    @PostMapping
    public DailySchedule create(@Valid @RequestBody CreateScheduleRequest req) {
        return dailyScheduleService.create(req);
    }

    @PutMapping("/{id}")
    public DailySchedule update(@PathVariable Long id, @Valid @RequestBody UpdateScheduleRequest req) {
        return dailyScheduleService.update(id, req);
    }

    /**
     * 标记完成（幂等）。
     */
    @PutMapping("/{id}/complete")
    public DailySchedule complete(@PathVariable Long id) {
        return dailyScheduleService.complete(id);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        return dailyScheduleService.delete(id);
    }
}
