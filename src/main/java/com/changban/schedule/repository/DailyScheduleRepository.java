package com.changban.schedule.repository;

import com.changban.schedule.entity.DailySchedule;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyScheduleRepository extends JpaRepository<DailySchedule, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DailySchedule> findForUpdateById(Long id);

    /**
     * 某日日程：先按是否有具体时刻（无时刻视为全天，排在最前），再按时刻、id。
     */
    List<DailySchedule> findByUserIdAndScheduleDateOrderByScheduledTimeAscIdAsc(Long userId, LocalDate scheduleDate);
}
