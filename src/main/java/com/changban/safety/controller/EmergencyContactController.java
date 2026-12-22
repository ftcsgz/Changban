package com.changban.safety.controller;

import com.changban.common.util.SecurityUtil;
import com.changban.safety.entity.EmergencyContact;
import com.changban.safety.repository.EmergencyContactRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/emergency-contacts")
public class EmergencyContactController {

    @Autowired
    private EmergencyContactRepository emergencyContactRepository;

    @Autowired
    private SecurityUtil securityUtil;

    @GetMapping
    public List<EmergencyContact> listMine() {
        Long uid = requireElder();
        return emergencyContactRepository.findByElderUserIdOrderByPriorityOrderAsc(uid);
    }

    @PostMapping
    public EmergencyContact create(@Valid @RequestBody EmergencyContactDto dto) {
        Long uid = requireElder();
        if (emergencyContactRepository.countByElderUserId(uid) >= 10) {
            throw new IllegalArgumentException("最多添加 10 个紧急联系人");
        }
        EmergencyContact e = new EmergencyContact();
        e.setElderUserId(uid);
        e.setPriorityOrder(dto.getPriorityOrder());
        e.setDisplayName(dto.getDisplayName().trim());
        e.setPhone(dto.getPhone().trim());
        e.setContactType(dto.getContactType() != null ? dto.getContactType() : "FAMILY");
        return emergencyContactRepository.save(e);
    }

    @PutMapping("/{id}")
    public EmergencyContact update(@PathVariable Long id, @Valid @RequestBody EmergencyContactDto dto) {
        Long uid = requireElder();
        EmergencyContact e = emergencyContactRepository.findById(id)
                .orElseThrow(() -> new SecurityException("记录不存在"));
        if (!uid.equals(e.getElderUserId())) {
            throw new SecurityException("无权修改");
        }
        e.setPriorityOrder(dto.getPriorityOrder());
        e.setDisplayName(dto.getDisplayName().trim());
        e.setPhone(dto.getPhone().trim());
        e.setContactType(dto.getContactType() != null ? dto.getContactType() : "FAMILY");
        return emergencyContactRepository.save(e);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Long uid = requireElder();
        EmergencyContact e = emergencyContactRepository.findById(id)
                .orElseThrow(() -> new SecurityException("记录不存在"));
        if (!uid.equals(e.getElderUserId())) {
            throw new SecurityException("无权删除");
        }
        emergencyContactRepository.deleteById(id);
    }

    private Long requireElder() {
        Long uid = securityUtil.getCurrentUserId();
        if (uid == null) {
            throw new SecurityException("未登录");
        }
        if (!"ROLE_ELDER".equals(securityUtil.getCurrentUserRole())) {
            throw new SecurityException("仅长辈可管理紧急联系人");
        }
        return uid;
    }

    @Data
    public static class EmergencyContactDto {
        @NotNull
        @Min(1)
        @Max(20)
        private Integer priorityOrder;
        @NotBlank
        @Size(max = 64)
        private String displayName;
        @NotBlank
        @Pattern(regexp = "^\\d{11}$", message = "手机号为11位数字")
        private String phone;
        @Size(max = 32)
        private String contactType;
    }
}
