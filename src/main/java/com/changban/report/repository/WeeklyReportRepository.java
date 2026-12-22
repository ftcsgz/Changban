package com.changban.report.repository;

import com.changban.report.entity.WeeklyReportIssue;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WeeklyReportRepository extends JpaRepository<WeeklyReportIssue, Long> {
    Optional<WeeklyReportIssue> findByUserIdAndWeekStart(Long userId, LocalDate weekStart);

    @Query("""
            select u.id from User u where u.role = 'ROLE_ELDER' and u.id > :afterId
            and not exists (select w.id from WeeklyReportIssue w where w.userId = u.id and w.weekStart = :start)
            order by u.id
            """)
    List<Long> dueElders(Long afterId, LocalDate start, Pageable page);

    @Query("""
            select h.status from HelpLog h where h.userId = :elderId
            and h.createTime >= :fromTime and h.createTime < :untilTime
            """)
    List<String> helpStatuses(Long elderId, LocalDateTime fromTime, LocalDateTime untilTime);
}
