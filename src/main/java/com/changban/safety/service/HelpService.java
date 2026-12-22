package com.changban.safety.service;

import com.changban.common.exception.ForbiddenException;
import com.changban.common.exception.ResourceNotFoundException;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.SecurityUtil;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.realtime.service.FamilyChange;
import com.changban.safety.entity.HelpLog;
import com.changban.safety.entity.HelpNotificationLog;
import com.changban.safety.entity.HelpProgress;
import com.changban.safety.repository.HelpLogRepository;
import com.changban.safety.repository.HelpNotificationLogRepository;
import com.changban.safety.repository.HelpProgressRepository;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Map;

@Service
public class HelpService {

    private final HelpLogRepository helpLogRepository;
    private final HelpNotificationLogRepository helpNotificationLogRepository;
    private final SecurityUtil securityUtil;
    private final AccessControlService accessControlService;
    private final EmergencyNotificationService emergencyNotificationService;
    private final ApplicationEventPublisher events;
    private final FamilyBindRepository bindings;
    private final HelpProgressRepository history;
    private final UserRepository users;

    public HelpService(
            HelpLogRepository helpLogRepository,
            HelpNotificationLogRepository helpNotificationLogRepository,
            SecurityUtil securityUtil,
            AccessControlService accessControlService,
            EmergencyNotificationService emergencyNotificationService,
            ApplicationEventPublisher events, FamilyBindRepository bindings,
            HelpProgressRepository history, UserRepository users) {
        this.helpLogRepository = helpLogRepository;
        this.helpNotificationLogRepository = helpNotificationLogRepository;
        this.securityUtil = securityUtil;
        this.accessControlService = accessControlService;
        this.emergencyNotificationService = emergencyNotificationService;
        this.events = events;
        this.bindings = bindings;
        this.history = history;
        this.users = users;
    }

    @Transactional
    public HelpLog createHelpLog() {
        Long uid = securityUtil.getCurrentUserId();
        if (uid == null) {
            throw new SecurityException("未登录");
        }
        if (!"ROLE_ELDER".equals(securityUtil.getCurrentUserRole())) {
            throw new SecurityException("仅长辈账号可发起一键求助");
        }
        HelpLog helpLog = new HelpLog();
        helpLog.setUserId(uid);
        helpLog.setCreateTime(LocalDateTime.now());
        helpLog.setStatus("pending");
        helpLog = helpLogRepository.save(helpLog);
        emergencyNotificationService.notifyHelpCreated(helpLog);
        events.publishEvent(FamilyChange.care("help", uid, uid, "created"));
        return helpLog;
    }

    @Transactional(readOnly = true)
    public List<HelpLogRepository.FamilyHelp> pendingForFamily() {
        accessControlService.assertRole(securityUtil.getCurrentUserRole(), "ROLE_FAMILY");
        return helpLogRepository.familyHelp(securityUtil.getCurrentUserId());
    }

    @Transactional(readOnly = true)
    public List<HelpLog> getHelpLogs(Long userId, String status) {
        accessControlService.assertElderOrFamilyForElder(
                securityUtil.getCurrentUserRole(),
                securityUtil.getCurrentUserId(),
                userId);
        List<HelpLog> logs = status != null && !status.isBlank()
                ? helpLogRepository.findByUserIdAndStatusOrderByCreateTimeDesc(userId, status)
                : helpLogRepository.findByUserIdOrderByCreateTimeDesc(userId);
        if (logs.isEmpty()) return logs;
        Map<Long, List<HelpProgress>> steps = history.findByHelpLogIdInOrderByIdAsc(
                logs.stream().map(HelpLog::getId).toList()).stream()
                .collect(Collectors.groupingBy(HelpProgress::getHelpLogId));
        logs.forEach(log -> log.setProgress(steps.getOrDefault(log.getId(), List.of())));
        return logs;
    }

    @Transactional(readOnly = true)
    public List<HelpNotificationLog> listNotifications(Long helpLogId) {
        HelpLog helpLog = helpLogRepository.findById(helpLogId)
                .orElseThrow(() -> new SecurityException("求助记录不存在"));
        accessControlService.assertCanManageHelpLog(
                securityUtil.getCurrentUserRole(),
                securityUtil.getCurrentUserId(),
                helpLog);
        return helpNotificationLogRepository.findByHelpLogIdOrderByTierIndexAsc(helpLogId);
    }

    @Transactional
    public Map<String, String> updateHelpStatus(Long id, Map<String, String> body) {
        String status = body.get("status");
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("状态不能为空");
        }
        if (!"DONE".equalsIgnoreCase(status.strip())) throw new IllegalArgumentException("仅支持确认处理完成");
        String revision = body.get("revision");
        return change(id, "done", revision == null ? null : Long.valueOf(revision));
    }

    @Transactional
    public Map<String, String> change(Long id, String action, Long revision) {
        accessControlService.assertRole(securityUtil.getCurrentUserRole(), "ROLE_FAMILY");
        Long actor = securityUtil.getCurrentUserId();
        // Lock in the same order as unbind. Read only the owner ID before acquiring either lock.
        Long elder = helpLogRepository.owner(id).orElseThrow(() -> new ResourceNotFoundException("求助记录不存在"));
        if (bindings.findByFamilyIdAndElderIdAndStatusIn(actor, elder, List.of("BOUND")).isEmpty()) {
            throw new ForbiddenException("当前家庭关系不可用");
        }
        HelpLog log = helpLogRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("求助记录不存在"));
        if ("DONE".equals(log.getStatus()) && "done".equals(action) && actor.equals(log.getCompletedBy())) {
            return Map.of("message", "已处理");
        }
        if (!"pending".equals(log.getStatus())) throw conflict("这条求助已处理");
        if (revision != null && log.getRevision() != revision) throw conflict("求助进度已变化，请重新核对");
        if (log.getClaimedBy() != null && !actor.equals(log.getClaimedBy())) throw conflict("其他家人已接手");
        LocalDateTime now = LocalDateTime.now();
        switch (action) {
            case "claimed" -> {
                if (log.getClaimedBy() != null) return Map.of("message", "已接手");
                log.setClaimedBy(actor);
                log.setClaimedAt(now);
            }
            case "contacted" -> {
                if (log.getClaimedBy() == null) throw conflict("请先接手这条求助");
                if (log.getContactedAt() != null) return Map.of("message", "已确认联系");
                log.setContactedAt(now);
            }
            case "released" -> {
                if (log.getClaimedBy() == null) throw conflict("这条求助尚未接手");
                release(log);
            }
            case "done" -> {
                // The original button explicitly confirms both contact and completion in one step.
                if (log.getClaimedBy() == null) {
                    log.setClaimedBy(actor);
                    log.setClaimedAt(now);
                    append(log, actor, "claimed", now);
                }
                if (log.getContactedAt() == null) {
                    log.setContactedAt(now);
                    append(log, actor, "contacted", now);
                }
                log.setStatus("DONE");
                log.setCompletedBy(actor);
                log.setCompletedAt(now);
            }
            default -> throw new IllegalArgumentException("无效的求助操作");
        }
        append(log, actor, action, now);
        events.publishEvent(FamilyChange.care("help", elder, actor, action));
        return Map.of("message", "求助进度已更新");
    }

    @EventListener
    public void releaseAfterUnbind(FamilyChange event) {
        if (!"binding".equals(event.notice().type()) || !"unbound".equals(event.notice().action())) return;
        Long elder = event.notice().elderId(), family = event.bindingFamilyId();
        for (HelpLog log : helpLogRepository.findByUserIdAndClaimedByAndStatusOrderByIdAsc(elder, family, "pending")) {
            release(log);
            append(log, family, "unbound", LocalDateTime.now());
            events.publishEvent(FamilyChange.care("help", elder, family, "released"));
        }
    }

    private void release(HelpLog log) {
        log.setClaimedBy(null);
        log.setClaimedAt(null);
        log.setContactedAt(null);
    }

    private void append(HelpLog log, Long actor, String action, LocalDateTime time) {
        HelpProgress entry = new HelpProgress();
        entry.setHelpLogId(log.getId());
        entry.setActorId(actor);
        entry.setActorName(users.findById(actor).map(User::getName).filter(n -> !n.isBlank()).orElse("家人"));
        entry.setEventAction(action);
        entry.setCreatedAt(time);
        history.save(entry);
    }

    private ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
