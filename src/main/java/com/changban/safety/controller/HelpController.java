package com.changban.safety.controller;

import com.changban.safety.entity.HelpLog;
import com.changban.safety.entity.HelpNotificationLog;
import com.changban.safety.service.HelpService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/help")
public class HelpController {

    private final HelpService helpService;

    public HelpController(HelpService helpService) {
        this.helpService = helpService;
    }

    /**
     * 一键求助：仅长辈本人可发起，忽略请求体中的 userId，防止伪造。
     */
    @PostMapping("/log")
    public HelpLog createHelpLog(@RequestBody(required = false) Map<String, Object> ignored) {
        return helpService.createHelpLog();
    }

    @GetMapping("/logs/{userId}")
    public List<HelpLog> getHelpLogs(
            @PathVariable Long userId,
            @RequestParam(required = false) String status) {
        return helpService.getHelpLogs(userId, status);
    }

    @GetMapping("/log/{helpLogId}/notifications")
    public List<HelpNotificationLog> listNotifications(@PathVariable Long helpLogId) {
        return helpService.listNotifications(helpLogId);
    }

    @PutMapping("/log/{id}/status")
    public Map<String, String> updateHelpStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return helpService.updateHelpStatus(id, body);
    }

    @PutMapping("/log/{id}/claim")
    public Map<String, String> claim(@PathVariable Long id, @RequestParam(required = false) Long revision) {
        return helpService.change(id, "claimed", revision);
    }

    @PutMapping("/log/{id}/contact")
    public Map<String, String> contact(@PathVariable Long id, @RequestParam(required = false) Long revision) {
        return helpService.change(id, "contacted", revision);
    }

    @PutMapping("/log/{id}/release")
    public Map<String, String> release(@PathVariable Long id, @RequestParam(required = false) Long revision) {
        return helpService.change(id, "released", revision);
    }
}
