package com.changban.report.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Table(name = "weekly_report_issue", uniqueConstraints =
        @UniqueConstraint(columnNames = {"user_id", "week_start"}))
public class WeeklyReportIssue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    public WeeklyReportIssue(Long userId, LocalDate weekStart, LocalDateTime issuedAt) {
        this.userId = userId;
        this.weekStart = weekStart;
        this.issuedAt = issuedAt;
    }
}
