package com.changban.safety.entity;

import jakarta.persistence.*;
import lombok.Data;

/**
 * 老人设置的紧急联系人分级（仅本人可维护）。
 */
@Entity
@Data
@Table(name = "emergency_contact")
public class EmergencyContact {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "elder_user_id", nullable = false)
    private Long elderUserId;

    /** 1 最先通知 */
    @Column(name = "priority_order", nullable = false)
    private Integer priorityOrder;

    @Column(nullable = false, length = 64)
    private String displayName;

    @Column(nullable = false, length = 11)
    private String phone;

    /** FAMILY / OTHER */
    @Column(name = "contact_type", length = 32)
    private String contactType;
}
