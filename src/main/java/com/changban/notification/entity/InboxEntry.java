package com.changban.notification.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One receipt per recipient. Keep message bodies, medication details and phone numbers out of this table. */
@Getter
@Setter
@Entity
@Table(name = "inbox_entry", uniqueConstraints = @UniqueConstraint(
        name = "uk_inbox_event", columnNames = {"recipient_id", "event_key"}))
public class InboxEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;
    private Long elderId;
    private Long bindingId;

    @Column(name = "event_key", nullable = false, length = 96)
    private String eventKey;
    @Column(nullable = false, length = 24)
    private String category;
    @Column(nullable = false, length = 32)
    private String eventAction;
    @Column(length = 160)
    private String summary;
    private LocalDate weekStart;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime readAt;
}
