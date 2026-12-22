package com.changban.notification.controller;

import com.changban.notification.service.InboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/family/inbox")
@RequiredArgsConstructor
public class InboxController {
    private final InboxService inbox;

    @GetMapping
    public InboxService.Feed list(@RequestParam(required = false) Long beforeId,
                                  @RequestParam(required = false) Long elderId,
                                  @RequestParam(required = false) String category,
                                  @RequestParam(defaultValue = "false") boolean unread) {
        return inbox.list(beforeId, elderId, category, unread);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> count() {
        return Map.of("unreadCount", inbox.unread());
    }

    @PutMapping("/{id}/read")
    public Map<String, Integer> read(@PathVariable Long id) {
        return Map.of("changed", inbox.read(id, true));
    }

    @PutMapping("/read-all")
    public Map<String, Integer> readAll(@RequestParam Long throughId) {
        return Map.of("changed", inbox.read(throughId, false));
    }
}
