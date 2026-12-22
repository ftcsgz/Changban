package com.changban.auth.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/** In-process quotas match the single-instance event service. No account state changes on failed proofs. */
@Component
class RecoveryLimits {
    private record Window(long expires, int attempts) {}
    private final Map<String, Window> windows = new HashMap<>();
    private long nextCleanup;

    synchronized void check(String key, int maximum, int seconds) {
        long now = System.currentTimeMillis();
        if (now >= nextCleanup) {
            windows.values().removeIf(window -> window.expires <= now);
            nextCleanup = now + 30_000;
        }
        var window = windows.get(key);
        if (window == null || now >= window.expires) {
            if (window == null && windows.size() >= 20_000) throw limited();
            window = new Window(now + seconds * 1000L, 0);
        }
        if (window.attempts >= maximum) throw limited();
        windows.put(key, new Window(window.expires, window.attempts + 1));
    }

    private ResponseStatusException limited() {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "操作过于频繁，请稍后重试。");
    }
}
