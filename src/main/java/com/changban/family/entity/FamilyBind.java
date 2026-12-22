package com.changban.family.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "family_bind")
public class FamilyBind {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "family_id")
    private Long familyId;

    @Column(name = "elder_id")
    private Long elderId;

    private String status; // PENDING, BOUND, REJECTED, WITHDRAWN, UNBOUND, EXPIRED

    /** ROLE_FAMILY or ROLE_ELDER; used to determine the sole request recipient. */
    @Column(name = "initiator_role")
    private String initiatorRole;

    @Column(name = "create_time")
    private LocalDateTime createTime;
}
