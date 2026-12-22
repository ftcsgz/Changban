package com.changban.user.controller;

import com.changban.common.util.SecurityUtil;
import com.changban.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 兼容已有的长辈端心跳上报，缺失或过期的时间戳不触发关怀提醒。
 */
@RestController
@RequestMapping("/api/user")
public class UserActivityController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SecurityUtil securityUtil;

    @PostMapping("/heartbeat")
    public Map<String, Object> heartbeat() {
        Long uid = securityUtil.getCurrentUserId();
        if (uid == null) {
            throw new SecurityException("未登录");
        }
        if (!"ROLE_ELDER".equals(securityUtil.getCurrentUserRole())) {
            throw new SecurityException("仅长辈端可上报心跳");
        }
        LocalDateTime now = LocalDateTime.now();
        if (userRepository.recordActivity(uid, now) == 0) throw new SecurityException("用户不存在");
        return Map.of("ok", true, "serverTime", now.toString());
    }
}
