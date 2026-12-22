package com.changban.safety.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "help_progress")
public class HelpProgress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long helpLogId;
    @Column(nullable = false)
    private Long actorId;
    @Column(nullable = false)
    private String actorName;
    @Column(nullable = false, length = 32)
    private String eventAction;
    @Column(nullable = false)
    private LocalDateTime createdAt;
}
