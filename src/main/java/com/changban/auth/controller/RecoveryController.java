package com.changban.auth.controller;

import com.changban.auth.service.RecoveryService;
import com.changban.common.util.SecurityUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class RecoveryController {
    private static final String RECOVERY = "/api/auth/recovery";
    private static final String SECURITY = "/api/user/security";
    private final RecoveryService recovery;
    private final SecurityUtil security;

    public RecoveryController(RecoveryService recovery, SecurityUtil security) {
        this.recovery = recovery;
        this.security = security;
    }

    public record Email(String email) {}
    public record Confirm(String password, String email, String code) {}
    public record Proof(String email, String code, String backup) {}
    public record Reset(String ticket, String newPassword) {}

    @PostMapping(RECOVERY + "/register-code")
    public Map<String, String> registerCode(@RequestBody Email body, HttpServletRequest request) {
        recovery.sendPublic(request.getRemoteAddr(), body.email(), true);
        return Map.of("message", "若邮箱可用，请在 10 分钟内输入邮件中的验证码。");
    }

    @PostMapping(RECOVERY + "/code")
    public Map<String, String> recoveryCode(@RequestBody Email body, HttpServletRequest request) {
        recovery.sendPublic(request.getRemoteAddr(), body.email(), false);
        return Map.of("message", "若此邮箱已验证，请在 10 分钟内输入邮件中的验证码。");
    }

    @PostMapping(RECOVERY + "/verify")
    public RecoveryService.Verified verify(@RequestBody Proof body, HttpServletRequest request) {
        return recovery.verify(body.email(), body.code(), body.backup(), request.getRemoteAddr());
    }

    @PostMapping(RECOVERY + "/reset")
    public Map<String, String> reset(@RequestBody Reset body, HttpServletRequest request) {
        recovery.reset(body.ticket(), body.newPassword(), request.getRemoteAddr());
        return Map.of("message", "密码已重置，请重新登录。");
    }

    @GetMapping(SECURITY)
    public RecoveryService.Settings settings() {
        return recovery.settings(security.getCurrentUserId());
    }

    @PostMapping(SECURITY + "/code")
    public Map<String, String> sendBind(@RequestBody Confirm body, HttpServletRequest request) {
        recovery.sendBind(security.getCurrentUserId(), body.password(), body.email(), request.getRemoteAddr());
        return Map.of("message", "若新邮箱可用，请在 10 分钟内输入邮件中的验证码。");
    }

    @PostMapping(SECURITY + "/email")
    public Map<String, String> bind(@RequestBody Confirm body, HttpServletRequest request) {
        recovery.bind(security.getCurrentUserId(), body.email(), body.code(), body.password(), request.getRemoteAddr());
        return Map.of("message", "邮箱已验证。");
    }

    @PostMapping(SECURITY + "/backup")
    public RecoveryService.Backup backup(@RequestBody Confirm body) {
        return recovery.createBackup(security.getCurrentUserId(), body.password());
    }
}
