package com.changban.common.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.exception.ForbiddenException;
import com.changban.common.exception.UnauthorizedException;
import com.changban.common.util.SecurityUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.safety.entity.HelpLog;
import org.springframework.stereotype.Service;

@Service
public class AccessControlService {

    private final FamilyBindRepository familyBindRepository;
    private final SecurityUtil securityUtil;

    public AccessControlService(FamilyBindRepository familyBindRepository, SecurityUtil securityUtil) {
        this.familyBindRepository = familyBindRepository;
        this.securityUtil = securityUtil;
    }

    public void checkAccess(Long elderId) {
        assertElderOrFamilyForElder(securityUtil.getCurrentUserRole(), securityUtil.getCurrentUserId(), elderId);
    }

    public void assertAuthenticated(Long currentUserId, String currentRole) {
        if (currentUserId == null || currentRole == null || currentRole.isBlank()) {
            throw new UnauthorizedException("请先登录");
        }
    }

    public void assertRole(String currentRole, String requiredRole) {
        if (!requiredRole.equals(currentRole)) {
            throw new ForbiddenException("无权执行此操作");
        }
    }

    public void assertElderSelf(Long currentUserId, Long elderId) {
        if (currentUserId == null || !currentUserId.equals(elderId)) {
            throw new ForbiddenException("无权访问该资源");
        }
    }

    public void assertFamilyBoundToElder(Long familyUserId, Long elderId) {
        if (!familyBindRepository.existsByFamilyIdAndElderIdAndStatus(familyUserId, elderId, "BOUND")) {
            throw new ForbiddenException("无权访问该老人数据");
        }
    }

    public void assertElderOrFamilyForElder(String role, Long currentUserId, Long elderId) {
        assertAuthenticated(currentUserId, role);
        if ("ROLE_ELDER".equals(role)) {
            assertElderSelf(currentUserId, elderId);
        } else if ("ROLE_FAMILY".equals(role)) {
            assertFamilyBoundToElder(currentUserId, elderId);
        } else {
            throw new ForbiddenException("无权访问");
        }
    }

    /** Only the recipient of a pending binding request may accept or reject it. */
    public void assertCanHandleBindingRequest(String role, Long currentUserId, FamilyBind bind) {
        assertAuthenticated(currentUserId, role);
        if (!"PENDING".equals(bind.getStatus())) {
            throw new ForbiddenException("该绑定申请已处理");
        }

        String initiatorRole = bind.getInitiatorRole();
        if (initiatorRole == null || initiatorRole.isBlank()) {
            throw new BadRequestException("该历史绑定申请缺少发起方向，无法安全处理，请重新发起申请");
        }
        if ("ROLE_FAMILY".equals(initiatorRole)
                && "ROLE_ELDER".equals(role)
                && currentUserId.equals(bind.getElderId())) {
            return;
        }
        if ("ROLE_ELDER".equals(initiatorRole)
                && "ROLE_FAMILY".equals(role)
                && currentUserId.equals(bind.getFamilyId())) {
            return;
        }
        throw new ForbiddenException("只有接收申请的一方可以处理");
    }

    public void assertCanManageHelpLog(String role, Long currentUserId, HelpLog helpLog) {
        Long elderId = helpLog.getUserId();
        if ("ROLE_ELDER".equals(role)) {
            assertElderSelf(currentUserId, elderId);
            return;
        }
        if ("ROLE_FAMILY".equals(role)) {
            assertFamilyBoundToElder(currentUserId, elderId);
            return;
        }
        throw new ForbiddenException("无权操作");
    }
}
