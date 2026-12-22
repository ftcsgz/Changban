package com.changban.family.service;

import com.changban.common.service.AccessControlService;
import com.changban.health.entity.HealthRecord;
import com.changban.health.repository.HealthRecordRepository;
import com.changban.health.service.DailySnapshotService;
import com.changban.medication.entity.Reminder;
import com.changban.medication.repository.ReminderRepository;
import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.repository.DailySafeLogRepository;
import com.changban.safety.repository.HelpLogRepository;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 聚合子女端查看父母今日摘要所需的报平安、活跃、求助与健康数据。
 */
@Service
@RequiredArgsConstructor
public class FamilyInsightService {

    private final AccessControlService accessControlService;
    private final UserRepository userRepository;
    private final DailySafeLogRepository dailySafeLogRepository;
    private final HelpLogRepository helpLogRepository;
    private final ReminderRepository reminderRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final DailySnapshotService dailySnapshotService;

    @Transactional(readOnly = true)
    public Map<String, Object> elderSummary(Long elderId) {
        accessControlService.checkAccess(elderId);

        User elder = userRepository.findById(elderId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));

        LocalDate today = LocalDate.now();
        DailySafeLog checkin = dailySafeLogRepository
                .findFirstByUserIdAndLogDateAndStatusOrderByIdDesc(elderId, today, "COMPLETED").orElse(null);
        boolean checkedIn = checkin != null;

        LocalDateTime lastAct = elder.getLastActivityAt();
        List<String> reasons = new ArrayList<>();
        HelpLogRepository.PendingCounts counts = helpLogRepository.pendingCounts(elderId);
        long pendingHelp = counts.getPendingCount();
        if (pendingHelp > 0) {
            reasons.add("有 " + pendingHelp + " 条站内求助待处理");
        }
        if (!checkedIn && !LocalTime.now().isBefore(LocalTime.of(18, 0))) {
            reasons.add("今日尚未报平安（18:00 后提醒）");
        }

        Map<String, Object> latestHealth = latestHealth(elderId);
        Map<String, Object> latestBp = latestBp(elderId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("elderId", elderId);
        out.put("elderName", elder.getName());
        out.put("checkedInToday", checkedIn);
        out.put("checkinTime", checkedIn ? checkin.getCheckinTime() : null);
        out.put("lastActivityAt", lastAct != null ? lastAct.toString() : null);
        out.put("needsAttention", !reasons.isEmpty());
        out.put("attentionReasons", reasons);
        out.put("pendingHelpCount", pendingHelp);
        out.put("unclaimedCount", counts.getUnclaimedCount());
        out.put("claimedCount", counts.getClaimedCount());
        out.put("contactedCount", counts.getContactedCount());
        List<Reminder> reminderList = reminderRepository.findByUserId(elderId);
        long pendingReminders = reminderList.stream()
                .filter(reminder -> reminder.getLastTakenDate() == null || !reminder.getLastTakenDate().equals(today))
                .count();
        out.put("reminderCount", pendingReminders);
        out.put("latestHealth", latestHealth);
        out.put("latestBp", latestBp.isEmpty() ? null : latestBp);
        out.put("dailySnapshot", dailySnapshotService.read(elderId, today));

        return out;
    }

    private Map<String, Object> latestHealth(Long elderId) {
        Map<String, Object> latestHealth = new LinkedHashMap<>();
        healthRecordRepository.findFirstByUserIdOrderByRecordDateDescIdDesc(elderId).ifPresentOrElse(record -> {
            latestHealth.put("type", record.getType());
            latestHealth.put("recordDate", record.getRecordDate() != null ? record.getRecordDate().toString() : "");
            latestHealth.put("summary", summarizeHealth(record));
            if ("BP".equals(record.getType())) {
                if (record.getSystolic() != null) {
                    latestHealth.put("systolic", record.getSystolic());
                }
                if (record.getDiastolic() != null) {
                    latestHealth.put("diastolic", record.getDiastolic());
                }
            }
        }, () -> latestHealth.put("summary", "暂无记录"));
        return latestHealth;
    }

    private Map<String, Object> latestBp(Long elderId) {
        Map<String, Object> latestBp = new LinkedHashMap<>();
        healthRecordRepository.findFirstByUserIdAndTypeOrderByRecordDateDescIdDesc(elderId, "BP").ifPresent(record -> {
            latestBp.put("recordDate", record.getRecordDate() != null ? record.getRecordDate().toString() : "");
            latestBp.put("summary", summarizeHealth(record));
            if (record.getSystolic() != null) {
                latestBp.put("systolic", record.getSystolic());
            }
            if (record.getDiastolic() != null) {
                latestBp.put("diastolic", record.getDiastolic());
            }
        });
        return latestBp;
    }

    private String summarizeHealth(HealthRecord record) {
        if ("BP".equals(record.getType()) && record.getSystolic() != null && record.getDiastolic() != null) {
            return "血压 " + record.getSystolic() + "/" + record.getDiastolic();
        }
        if (record.getValue() != null) {
            return record.getType() + " " + record.getValue() + (record.getUnit() != null ? record.getUnit() : "");
        }
        return "健康记录";
    }
}
