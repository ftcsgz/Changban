package com.changban.family.controller;

import com.changban.family.service.FamilyBindService;
import com.changban.safety.repository.HelpLogRepository;
import com.changban.safety.service.HelpService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/family")
public class FamilyController {

    private final FamilyBindService familyBindService;
    private final HelpService helpService;

    public FamilyController(FamilyBindService familyBindService, HelpService helpService) {
        this.familyBindService = familyBindService;
        this.helpService = helpService;
    }

    @GetMapping("/pending-help")
    public List<HelpLogRepository.FamilyHelp> pendingHelp() {
        return helpService.pendingForFamily();
    }

    // 子女获取已绑定的老人列表
    @GetMapping("/elders")
    public List<Map<String, Object>> getMyElders() {
        return familyBindService.listMyElders();
    }

    // 老人获取已绑定的子女列表
    @GetMapping("/my-family")
    public List<Map<String, Object>> getMyFamily() {
        return familyBindService.listMyFamilies();
    }
}
