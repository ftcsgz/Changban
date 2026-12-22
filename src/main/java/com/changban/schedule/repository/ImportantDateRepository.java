package com.changban.schedule.repository;

import com.changban.schedule.entity.ImportantDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportantDateRepository extends JpaRepository<ImportantDate, Long> {

    List<ImportantDate> findByUserIdOrderByEventMonthAscEventDayAsc(Long userId);
}
