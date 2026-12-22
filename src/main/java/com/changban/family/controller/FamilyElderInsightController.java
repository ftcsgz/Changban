package com.changban.family.controller;

import com.changban.family.service.FamilyInsightService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 子女端「今日父母摘要」。
 */
@RestController
@RequestMapping("/api/family/insight")
public class FamilyElderInsightController {

    private final FamilyInsightService familyInsightService;

    public FamilyElderInsightController(FamilyInsightService familyInsightService) {
        this.familyInsightService = familyInsightService;
    }

    @GetMapping("/elder/{elderId}")
    public Map<String, Object> elderSummary(@PathVariable Long elderId) {
        return familyInsightService.elderSummary(elderId);
    }
}
