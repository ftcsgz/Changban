package com.changban.safety.controller;

import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.service.SafeCheckinService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 每日报平安接口
 */
@RestController
@RequestMapping("/api/safe")
public class SafeCheckinController {

    private final SafeCheckinService safeCheckinService;

    public SafeCheckinController(SafeCheckinService safeCheckinService) {
        this.safeCheckinService = safeCheckinService;
    }

    /**
     * 手动报平安
     */
    @PostMapping("/checkin")
    public Map<String, String> checkIn() {
        return safeCheckinService.checkIn();
    }

    /**
     * 自动报平安（当有健康数据时）
     */
    @PostMapping("/auto-checkin")
    public Map<String, String> autoCheckIn(@RequestBody Map<String, Object> healthData) {
        return safeCheckinService.autoCheckIn(healthData);
    }

    /**
     * 查询今日是否已报平安
     */
    @GetMapping("/today-status")
    public Map<String, Object> getTodayStatus() {
        return safeCheckinService.getTodayStatus();
    }

    /**
     * 查询历史报平安记录
     */
    @GetMapping("/history")
    public List<DailySafeLog> getHistory(@RequestParam(required = false) Integer days) {
        return safeCheckinService.getHistory(days);
    }
}
