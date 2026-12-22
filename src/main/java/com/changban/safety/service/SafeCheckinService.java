package com.changban.safety.service;

import com.changban.common.exception.ForbiddenException;
import com.changban.common.util.SecurityUtil;
import com.changban.health.repository.HealthRecordRepository;
import com.changban.realtime.service.FamilyChange;
import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.repository.DailySafeLogRepository;
import com.changban.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SafeCheckinService {

    private final DailySafeLogRepository dailySafeLogRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final UserRepository userRepository;
    private final SecurityUtil securityUtil;
    private final ApplicationEventPublisher events;

    public SafeCheckinService(
            DailySafeLogRepository dailySafeLogRepository,
            HealthRecordRepository healthRecordRepository,
            UserRepository userRepository,
            SecurityUtil securityUtil,
            ApplicationEventPublisher events) {
        this.dailySafeLogRepository = dailySafeLogRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.userRepository = userRepository;
        this.securityUtil = securityUtil;
        this.events = events;
    }

    @Transactional
    public Map<String, String> checkIn() {
        return saveCheckin(null);
    }

    @Transactional
    public Map<String, String> autoCheckIn(Map<String, Object> healthData) {
        if (!(healthData.get("type") instanceof String type) || type.isBlank()) {
            throw new IllegalArgumentException("请选择健康记录类型");
        }
        return saveCheckin(type);
    }

    private Map<String, String> saveCheckin(String healthType) {
        Long userId = currentElder();
        // Serialize manual and automatic submissions, including the first check-in of the day.
        userRepository.findForUpdateById(userId).orElseThrow(() -> new ForbiddenException("长辈账号不存在"));
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        if (completedCheckin(userId, today) != null) {
            return Map.of("message", "今天已经报过平安了");
        }
        if (healthType != null && !healthRecordRepository.existsByUserIdAndTypeAndRecordDate(
                userId, healthType, today)) {
            return Map.of("message", "今天还没有此类健康记录，未自动报平安");
        }
        DailySafeLog log = new DailySafeLog();
        log.setUserId(userId);
        log.setLogDate(today);
        log.setCheckinTime(now);
        log.setType(healthType == null ? "MANUAL" : "AUTO");
        log.setStatus("COMPLETED");
        log.setCreateTime(now);
        dailySafeLogRepository.save(log);
        events.publishEvent(FamilyChange.care("checkin", userId, userId, "created"));
        return Map.of("message", "已记录今日平安，已绑定的家人可在站内查看");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTodayStatus() {
        LocalDate today = LocalDate.now();
        DailySafeLog log = completedCheckin(currentElder(), today);
        Map<String, Object> result = new HashMap<>();
        result.put("hasCheckedIn", log != null);
        result.put("date", today.toString());
        if (log != null) {
            result.put("checkinTime", log.getCheckinTime());
            result.put("type", log.getType());
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DailySafeLog> getHistory(Integer days) {
        int limitDays = days == null ? 30 : days;
        if (limitDays < 1 || limitDays > 366) {
            throw new IllegalArgumentException("查询天数须在 1 至 366 天之间");
        }
        LocalDate today = LocalDate.now();
        return dailySafeLogRepository.findByUserIdAndLogDateBetweenOrderByLogDateDescCheckinTimeDesc(
                currentElder(), today.minusDays(limitDays - 1L), today);
    }

    private DailySafeLog completedCheckin(Long userId, LocalDate day) {
        return dailySafeLogRepository.findFirstByUserIdAndLogDateAndStatusOrderByIdDesc(
                userId, day, "COMPLETED").orElse(null);
    }

    private Long currentElder() {
        if (!"ROLE_ELDER".equals(securityUtil.getCurrentUserRole())) {
            throw new ForbiddenException("报平安仅限长辈本人操作");
        }
        return securityUtil.getCurrentUserId();
    }
}
