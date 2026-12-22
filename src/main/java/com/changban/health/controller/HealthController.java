package com.changban.health.controller;

import com.changban.health.dto.CreateHealthRecordRequest;
import com.changban.health.entity.BpRecord;
import com.changban.health.entity.HealthRecord;
import com.changban.health.service.HealthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/bp/{userId}")
    public List<BpRecord> getBpRecords(@PathVariable Long userId) {
        return healthService.getBpRecords(userId);
    }

    @GetMapping("/records/{userId}")
    public List<HealthRecord> getHealthRecords(
            @PathVariable Long userId,
            @RequestParam String type,
            @RequestParam(required = false) String range,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return healthService.getHealthRecords(userId, type, range, startDate, endDate);
    }

    @PostMapping("/records")
    public HealthRecord addHealthRecord(@Valid @RequestBody CreateHealthRecordRequest record) {
        return healthService.addHealthRecord(record);
    }
}
