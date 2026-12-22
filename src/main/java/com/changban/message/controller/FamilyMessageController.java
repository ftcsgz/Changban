package com.changban.message.controller;

import com.changban.message.dto.CreateFamilyMessageRequest;
import com.changban.message.dto.FamilyMessageView;
import com.changban.message.service.FamilyMessageService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 家庭留言板：会话以长辈 {@code elderId} 为维度，长辈本人与已绑定子女可读写最近 50 条。
 */
@RestController
@RequestMapping("/api/family/messages")
public class FamilyMessageController {

    private final FamilyMessageService familyMessageService;

    public FamilyMessageController(FamilyMessageService familyMessageService) {
        this.familyMessageService = familyMessageService;
    }

    @GetMapping("/{elderId}")
    public List<FamilyMessageView> list(@PathVariable Long elderId) {
        return familyMessageService.list(elderId);
    }

    @PostMapping
    public FamilyMessageView create(@Valid @RequestBody CreateFamilyMessageRequest req) {
        return familyMessageService.create(req);
    }
}
