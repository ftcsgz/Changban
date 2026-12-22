package com.changban.message.service;

import com.changban.common.service.AccessControlService;
import com.changban.common.util.SecurityUtil;
import com.changban.message.dto.CreateFamilyMessageRequest;
import com.changban.message.dto.FamilyMessageView;
import com.changban.message.entity.FamilyMessage;
import com.changban.message.repository.FamilyMessageRepository;
import com.changban.realtime.service.FamilyChange;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class FamilyMessageService {

    private final FamilyMessageRepository familyMessageRepository;
    private final AccessControlService accessControlService;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;
    private final ApplicationEventPublisher events;

    public FamilyMessageService(
            FamilyMessageRepository familyMessageRepository,
            AccessControlService accessControlService,
            UserRepository userRepository,
            SecurityUtil securityUtil,
            ApplicationEventPublisher events) {
        this.familyMessageRepository = familyMessageRepository;
        this.accessControlService = accessControlService;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<FamilyMessageView> list(Long elderId) {
        accessControlService.checkAccess(elderId);
        List<FamilyMessage> rows = familyMessageRepository.findTop50ByElderIdOrderByCreatedAtDesc(elderId);
        List<FamilyMessage> chronological = new ArrayList<>(rows);
        Collections.reverse(chronological);
        return chronological.stream().map(this::toView).toList();
    }

    @Transactional
    public FamilyMessageView create(CreateFamilyMessageRequest req) {
        accessControlService.checkAccess(req.getElderId());
        String text = req.getContent().trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("内容不能为空");
        }
        Long uid = securityUtil.getCurrentUserId();
        String role = securityUtil.getCurrentUserRole();
        FamilyMessage m = new FamilyMessage();
        m.setElderId(req.getElderId());
        m.setSenderUserId(uid);
        m.setSenderRole(role);
        m.setContent(text.length() > 512 ? text.substring(0, 512) : text);
        m = familyMessageRepository.save(m);
        events.publishEvent(FamilyChange.care("message", m.getElderId(), uid, "created"));
        return toView(m);
    }

    private FamilyMessageView toView(FamilyMessage m) {
        String name = userRepository.findById(m.getSenderUserId())
                .map(User::getName)
                .filter(n -> n != null && !n.isBlank())
                .orElse("用户");
        return FamilyMessageView.builder()
                .id(m.getId())
                .elderId(m.getElderId())
                .senderUserId(m.getSenderUserId())
                .senderName(name)
                .senderRole(m.getSenderRole())
                .content(m.getContent())
                .createdAt(m.getCreatedAt())
                .build();
    }
}
