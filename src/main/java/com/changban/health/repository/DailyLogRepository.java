package com.changban.health.repository;

import com.changban.health.util.HealthDateRange;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** 每位用户每天至多一条的日记录共享这两种查询。 */
@NoRepositoryBean
public interface DailyLogRepository<T> extends JpaRepository<T, Long> {

    Optional<T> findByUserIdAndLogDate(Long userId, LocalDate logDate);

    List<T> findByUserIdAndLogDateBetweenOrderByLogDateDesc(Long userId, LocalDate start, LocalDate end);

    default List<T> findInRange(Long userId, HealthDateRange dates) {
        return findByUserIdAndLogDateBetweenOrderByLogDateDesc(userId, dates.start(), dates.end());
    }
}
