package com.changban.safety.entity;

import lombok.Data;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@Table(name = "help_log")
public class HelpLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    private String status;

    // Open requests stay "pending" until completion, including those already claimed or contacted.
    @Version
    private long revision;
    private Long claimedBy;
    private LocalDateTime claimedAt;
    private LocalDateTime contactedAt;
    private Long completedBy;
    private LocalDateTime completedAt;

    @Transient
    private List<HelpProgress> progress = List.of();
}
