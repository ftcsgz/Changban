package com.changban.family.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.exception.ForbiddenException;
import com.changban.common.exception.ResourceNotFoundException;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.SecurityUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.realtime.service.FamilyChange;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FamilyBindService {

    private static final String ROLE_ELDER = "ROLE_ELDER";
    private static final String ROLE_FAMILY = "ROLE_FAMILY";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_BOUND = "BOUND";
    private static final String STATUS_REJECTED = "REJECTED";

    private final FamilyBindRepository familyBindRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;
    private final AccessControlService accessControlService;
    private final ApplicationEventPublisher events;

    public FamilyBindService(
            FamilyBindRepository familyBindRepository,
            UserRepository userRepository,
            SecurityUtil securityUtil,
            AccessControlService accessControlService,
            ApplicationEventPublisher events) {
        this.familyBindRepository = familyBindRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
        this.accessControlService = accessControlService;
        this.events = events;
    }

    @Transactional
    public Map<String, String> requestBind(Map<String, String> request) {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_FAMILY);

        String elderPhone = request.get("elderPhone");
        if (elderPhone == null || elderPhone.isBlank()) {
            throw new BadRequestException("请输入父母手机号");
        }

        User elder = userRepository.findByPhone(checkedPhone(elderPhone))
                .orElseThrow(() -> new ResourceNotFoundException("未找到该父母用户"));
        if (!ROLE_ELDER.equals(elder.getRole())) {
            throw new BadRequestException("目标账号不是父母角色");
        }
        if (currentUser.id().equals(elder.getId())) {
            throw new BadRequestException("不能绑定自己");
        }

        assertNoExistingBinding(currentUser.id(), elder.getId());
        savePendingBinding(currentUser.id(), elder.getId(), ROLE_FAMILY);
        return successMessage("绑定请求已发送");
    }

    @Transactional
    public Map<String, String> requestBindByElder(Map<String, String> request) {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_ELDER);

        String familyPhone = request.get("familyPhone");
        if (familyPhone == null || familyPhone.isBlank()) {
            throw new BadRequestException("请输入子女手机号");
        }

        User family = userRepository.findByPhone(checkedPhone(familyPhone))
                .orElseThrow(() -> new ResourceNotFoundException("未找到该子女用户"));
        if (!ROLE_FAMILY.equals(family.getRole())) {
            throw new BadRequestException("目标账号不是子女角色");
        }
        if (currentUser.id().equals(family.getId())) {
            throw new BadRequestException("不能绑定自己");
        }

        assertNoExistingBinding(family.getId(), currentUser.id());
        savePendingBinding(family.getId(), currentUser.id(), ROLE_ELDER);
        return successMessage("绑定请求已发送");
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPendingRequestsForElder(Long elderId) {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_ELDER);
        accessControlService.assertElderSelf(currentUser.id(), elderId);
        return listFamilyInitiatedPendingRequests(elderId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyFamilies() {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_ELDER);

        List<Long> ids = familyBindRepository.findByElderIdAndStatus(currentUser.id(), STATUS_BOUND)
                .stream().map(FamilyBind::getFamilyId).distinct().toList();
        return boundMembers(ids, ROLE_FAMILY);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyElders() {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_FAMILY);

        List<Long> ids = familyBindRepository.findByFamilyIdAndStatus(currentUser.id(), STATUS_BOUND)
                .stream().map(FamilyBind::getElderId).distinct().toList();
        return boundMembers(ids, ROLE_ELDER);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPendingRequestsForFamily(Long familyId) {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_FAMILY);
        if (!currentUser.id().equals(familyId)) {
            throw new ForbiddenException("无权访问");
        }
        return listElderInitiatedPendingRequests(familyId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPendingRequestsForCurrentElder() {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_ELDER);
        return listFamilyInitiatedPendingRequests(currentUser.id());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPendingRequestsForCurrentFamily() {
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertRole(currentUser.role(), ROLE_FAMILY);
        return listElderInitiatedPendingRequests(currentUser.id());
    }

    @Transactional
    public Map<String, String> handleRequest(Long requestId, Map<String, String> body) {
        FamilyBind bind = familyBindRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("绑定申请不存在"));
        CurrentUser currentUser = requireCurrentUser();
        accessControlService.assertCanHandleBindingRequest(currentUser.role(), currentUser.id(), bind);

        String action = body.get("action");
        if ("accept".equals(action)) {
            bind.setStatus(STATUS_BOUND);
        } else if ("reject".equals(action)) {
            bind.setStatus(STATUS_REJECTED);
        } else {
            throw new BadRequestException("无效操作");
        }
        familyBindRepository.save(bind);
        events.publishEvent(FamilyChange.binding(bind.getElderId(), bind.getFamilyId(), currentUser.id(),
                "accept".equals(action) ? "accepted" : "rejected"));
        return successMessage("处理成功");
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOutgoing() {
        CurrentUser user = requireCurrentUser();
        boolean family = ROLE_FAMILY.equals(user.role());
        List<FamilyBind> requests = family
                ? familyBindRepository.findByFamilyIdAndInitiatorRoleAndStatus(user.id(), user.role(), STATUS_PENDING)
                : familyBindRepository.findByElderIdAndInitiatorRoleAndStatus(user.id(), user.role(), STATUS_PENDING);
        return requests.stream().map(bind -> {
            Long targetId = family ? bind.getElderId() : bind.getFamilyId();
            Map<String, Object> result = new HashMap<>();
            result.put("id", bind.getId());
            result.put("targetId", targetId);
            result.put("targetName", userRepository.findById(targetId).map(User::getName).orElse("未知用户"));
            result.put("createTime", bind.getCreateTime());
            return result;
        }).toList();
    }

    @Transactional
    public Map<String, String> withdraw(Long requestId) {
        CurrentUser user = requireCurrentUser();
        FamilyBind bind = familyBindRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("绑定申请不存在"));
        Long sender = ROLE_FAMILY.equals(user.role()) ? bind.getFamilyId() : bind.getElderId();
        if (!user.role().equals(bind.getInitiatorRole()) || !user.id().equals(sender)) {
            throw new ForbiddenException("只有发起人可以撤回申请");
        }
        if (!STATUS_PENDING.equals(bind.getStatus())) {
            throw new BadRequestException("该申请已处理，请刷新后查看");
        }
        bind.setStatus("WITHDRAWN");
        events.publishEvent(FamilyChange.binding(bind.getElderId(), bind.getFamilyId(), user.id(), "withdrawn"));
        return successMessage("已撤回绑定申请");
    }

    @Transactional
    public Map<String, String> unbind(Long memberId) {
        CurrentUser user = requireCurrentUser();
        boolean family = ROLE_FAMILY.equals(user.role());
        Long familyId = family ? user.id() : memberId;
        Long elderId = family ? memberId : user.id();
        List<FamilyBind> active = familyBindRepository.findByFamilyIdAndElderIdAndStatusIn(
                familyId, elderId, List.of(STATUS_BOUND, STATUS_PENDING));
        if (active.stream().noneMatch(bind -> STATUS_BOUND.equals(bind.getStatus()))) {
            throw new ForbiddenException("没有可解除的家庭关系");
        }
        // Historical duplicates must not leave access or an old invitation active.
        for (FamilyBind bind : active) {
            bind.setStatus(STATUS_BOUND.equals(bind.getStatus()) ? "UNBOUND" : "EXPIRED");
        }
        events.publishEvent(FamilyChange.binding(elderId, familyId, user.id(), "unbound"));
        return successMessage("家庭关系已解除");
    }

    private static String checkedPhone(String phone) {
        if (!phone.trim().matches("[0-9]{11}")) {
            throw new BadRequestException("请输入 11 位手机号");
        }
        return phone.trim();
    }

    private CurrentUser requireCurrentUser() {
        Long currentUserId = securityUtil.getCurrentUserId();
        String currentRole = securityUtil.getCurrentUserRole();
        accessControlService.assertAuthenticated(currentUserId, currentRole);
        if (!ROLE_ELDER.equals(currentRole) && !ROLE_FAMILY.equals(currentRole)) {
            throw new ForbiddenException("无权管理家庭关系");
        }
        return new CurrentUser(currentUserId, currentRole);
    }

    private void assertNoExistingBinding(Long familyId, Long elderId) {
        // Both directions lock the same user even when no invitation row exists yet.
        userRepository.findForUpdateById(elderId);
        List<FamilyBind> existing = familyBindRepository.findByFamilyIdAndElderIdAndStatusIn(
                familyId, elderId, List.of(STATUS_PENDING, STATUS_BOUND));
        for (FamilyBind bind : existing) {
            if (STATUS_BOUND.equals(bind.getStatus())) {
                throw new BadRequestException("你们已经是家人关系了，无需重复绑定");
            }
            if (bind.getInitiatorRole() == null || bind.getInitiatorRole().isBlank()) {
                bind.setStatus("EXPIRED");
            } else {
                throw new BadRequestException("已有待处理申请，请查看家庭绑定列表");
            }
        }
    }

    private void savePendingBinding(Long familyId, Long elderId, String initiatorRole) {
        FamilyBind bind = new FamilyBind();
        bind.setFamilyId(familyId);
        bind.setElderId(elderId);
        bind.setStatus(STATUS_PENDING);
        bind.setInitiatorRole(initiatorRole);
        bind.setCreateTime(LocalDateTime.now());
        familyBindRepository.save(bind);
        events.publishEvent(FamilyChange.binding(elderId, familyId,
                ROLE_FAMILY.equals(initiatorRole) ? familyId : elderId, "requested"));
    }

    private List<Map<String, Object>> listFamilyInitiatedPendingRequests(Long elderId) {
        return familyBindRepository.findByElderIdAndInitiatorRoleAndStatus(
                        elderId, ROLE_FAMILY, STATUS_PENDING)
                .stream()
                .map(this::toFamilyPendingResponse)
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> listElderInitiatedPendingRequests(Long familyId) {
        return familyBindRepository.findByFamilyIdAndInitiatorRoleAndStatus(
                        familyId, ROLE_ELDER, STATUS_PENDING)
                .stream()
                .map(this::toElderPendingResponse)
                .collect(Collectors.toList());
    }

    private Map<String, Object> toFamilyPendingResponse(FamilyBind bind) {
        Map<String, Object> response = new HashMap<>();
        response.put("id", bind.getId());
        User family = userRepository.findById(bind.getFamilyId()).orElse(null);
        response.put("familyName", family != null ? family.getName() : "未知用户");
        response.put("familyPhoneMasked", maskedPhone(family));
        response.put("familyGender", family != null ? family.getGender() : null);
        response.put("createTime", bind.getCreateTime());
        response.put("direction", "family_to_elder");
        return response;
    }

    private Map<String, Object> toElderPendingResponse(FamilyBind bind) {
        Map<String, Object> response = new HashMap<>();
        response.put("id", bind.getId());
        User elder = userRepository.findById(bind.getElderId()).orElse(null);
        response.put("elderName", elder != null ? elder.getName() : "未知用户");
        response.put("elderPhoneMasked", maskedPhone(elder));
        response.put("elderGender", elder != null ? elder.getGender() : null);
        response.put("createTime", bind.getCreateTime());
        response.put("direction", "elder_to_family");
        return response;
    }

    private String maskedPhone(User user) {
        String phone = user == null ? null : user.getPhone();
        return phone != null && phone.length() == 11 ? "*******" + phone.substring(7) : null;
    }

    private List<Map<String, Object>> boundMembers(List<Long> ids, String role) {
        return userRepository.findAllById(ids).stream().filter(user -> role.equals(user.getRole())).map(user -> {
            Map<String, Object> response = new HashMap<>();
            response.put("id", user.getId());
            response.put("name", user.getName());
            response.put("gender", user.getGender());
            response.put("role", role);
            response.put("phone", user.getPhone());
            response.put("avatarUrl", user.getAvatarUrl());
            response.put("relation", ROLE_FAMILY.equals(role) ? "子女" : "老人");
            return response;
        }).toList();
    }

    private Map<String, String> successMessage(String message) {
        Map<String, String> result = new HashMap<>();
        result.put("message", message);
        return result;
    }

    private record CurrentUser(Long id, String role) {
    }
}
