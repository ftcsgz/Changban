package com.changban.safety.repository;

import com.changban.safety.entity.DailySafeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailySafeLogRepository extends JpaRepository<DailySafeLog, Long> {
    
    // 查找指定日期的报平安记录
    Optional<DailySafeLog> findFirstByUserIdAndLogDateAndStatusOrderByIdDesc(
            Long userId, LocalDate logDate, String status);
    
    // 查找用户最近的报平安记录
    List<DailySafeLog> findByUserIdAndLogDateBetweenOrderByLogDateDescCheckinTimeDesc(
            Long userId, LocalDate start, LocalDate end);
    
    // 检查今天是否已报平安
    boolean existsByUserIdAndLogDate(Long userId, LocalDate logDate);
}
