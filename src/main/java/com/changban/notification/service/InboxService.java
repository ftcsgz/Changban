package com.changban.notification.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.exception.ResourceNotFoundException;
import com.changban.common.util.SecurityUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.notification.entity.InboxEntry;
import com.changban.notification.repository.InboxRepository;
import com.changban.realtime.service.FamilyChange;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InboxService {
    private static final int PAGE_SIZE = 20;
    private static final Set<String> TYPES =
            Set.of("help", "message", "reminder", "checkin", "binding", "security", "weekly");
    private final InboxRepository inbox;
    private final UserRepository users;
    private final FamilyBindRepository bindings;
    private final SecurityUtil security;
    private final ApplicationEventPublisher events;

    public record Item(Long id, Long elderId, String elderName, String category, String action, String summary,
                       LocalDate weekStart, LocalDateTime createdAt, LocalDateTime readAt) {}
    public record Feed(List<Item> items, Long nextBeforeId, long unreadCount, Long newestId) {}
    public record Changed(Long recipientId) {}

    @Transactional(readOnly = true)
    public Feed list(Long beforeId, Long elderId, String category, boolean unread) {
        if ((beforeId != null && beforeId < 1) || (elderId != null && elderId < 1)
                || (category != null && !TYPES.contains(category))) {
            throw new BadRequestException("消息筛选条件无效");
        }
        Long me = security.getCurrentUserId();
        List<InboxEntry> page = inbox.entries(me, beforeId, elderId, category, unread,
                PageRequest.of(0, PAGE_SIZE + 1));
        List<Long> elders = page.stream().map(InboxEntry::getElderId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> names = new HashMap<>();
        users.findAllById(elders).forEach(u -> names.put(u.getId(), u.getName()));
        List<Item> items = page.stream().limit(PAGE_SIZE)
                .map(i -> new Item(i.getId(), i.getElderId(), names.get(i.getElderId()), i.getCategory(),
                        i.getEventAction(), i.getSummary(), i.getWeekStart(), i.getCreatedAt(), i.getReadAt()))
                .toList();
        Long cursor = page.size() > PAGE_SIZE ? items.get(PAGE_SIZE - 1).id() : null;
        return new Feed(items, cursor, inbox.unreadCount(me), inbox.newestId(me));
    }

    @Transactional(readOnly = true)
    public long unread() {
        return inbox.unreadCount(security.getCurrentUserId());
    }

    @Transactional
    public int read(Long throughId, boolean single) {
        if (throughId == null || throughId < 1) throw new BadRequestException("缺少有效的消息编号");
        Long me = security.getCurrentUserId();
        if (inbox.visibleById(me, throughId) != 1) throw new ResourceNotFoundException("消息不存在或已失效");
        int count = inbox.markRead(me, throughId, single, LocalDateTime.now());
        if (count > 0) events.publishEvent(new Changed(me));
        return count;
    }

    /** Synchronous listener. Receipts commit or roll back with the business write, even with no live tabs. */
    @EventListener
    public void record(FamilyChange change) {
        FamilyChange.Notice n = change.notice();
        String key = UUID.randomUUID().toString();
        if ("binding".equals(n.type())) {
            // Invitations precede consent. Use only generic account notices without family identifiers.
            Long to = n.elderId().equals(n.actorId()) ? change.bindingFamilyId() : n.elderId();
            save(to, null, null, key, n.type(), n.action(), null, null);
            return;
        }
        if (!TYPES.contains(n.type())) return;
        Map<Long, Long> family = family(n.elderId());
        if (!n.elderId().equals(n.actorId()) && family.containsKey(n.actorId())) {
            save(n.elderId(), n.elderId(), family.get(n.actorId()), key, n.type(), n.action(), null, null);
        }
        family.forEach((recipient, binding) -> {
            if (!recipient.equals(n.actorId())) {
                save(recipient, n.elderId(), binding, key, n.type(), n.action(), null, null);
            }
        });
    }

    private Map<Long, Long> family(Long elder) {
        Map<Long, Long> members = new HashMap<>();
        for (FamilyBind bind : bindings.findByElderIdAndStatus(elder, "BOUND")) {
            members.merge(bind.getFamilyId(), bind.getId(), Math::max);
        }
        return members;
    }

    @Transactional
    public void security(Long userId, String text) {
        if (text == null || text.isBlank() || text.length() > 160) throw new BadRequestException("安全通知内容无效");
        save(userId, null, null, UUID.randomUUID().toString(), "security", "updated", text, null);
        events.publishEvent(new Changed(userId));
    }

    @Transactional
    public void publishWeekly(Long elderId, LocalDate weekStart) {
        User elder = users.findForUpdateById(elderId).orElseThrow(() -> new ResourceNotFoundException("家人不存在"));
        if (!"ROLE_ELDER".equals(elder.getRole())) throw new BadRequestException("周报需要父母账号");
        String key = "week:" + elderId + ":" + weekStart;
        Map<Long, Long> recipients = family(elderId);
        recipients.put(elderId, null);
        recipients.forEach((id, bind) -> {
            if (!inbox.existsByRecipientIdAndEventKey(id, key)) {
                save(id, elderId, bind, key, "weekly", "created", null, weekStart);
                events.publishEvent(new Changed(id));
            }
        });
    }

    private void save(Long recipient, Long elder, Long binding, String key, String category, String action,
                      String summary, LocalDate weekStart) {
        InboxEntry entry = new InboxEntry();
        entry.setRecipientId(recipient);
        entry.setElderId(elder);
        entry.setBindingId(binding);
        entry.setEventKey(key);
        entry.setCategory(category);
        entry.setEventAction(action);
        entry.setSummary(summary);
        entry.setWeekStart(weekStart);
        entry.setCreatedAt(LocalDateTime.now());
        inbox.save(entry);
    }
}
