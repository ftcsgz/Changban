package com.changban.common.config;

import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.health.entity.ExerciseLog;
import com.changban.health.entity.HealthRecord;
import com.changban.health.entity.SleepLog;
import com.changban.health.entity.Spo2Log;
import com.changban.health.entity.WeightLog;
import com.changban.health.repository.ExerciseLogRepository;
import com.changban.health.repository.HealthRecordRepository;
import com.changban.health.repository.SleepLogRepository;
import com.changban.health.repository.Spo2LogRepository;
import com.changban.health.repository.WeightLogRepository;
import com.changban.medication.entity.Reminder;
import com.changban.medication.repository.ReminderRepository;
import com.changban.message.entity.FamilyMessage;
import com.changban.message.repository.FamilyMessageRepository;
import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.entity.HelpLog;
import com.changban.safety.repository.DailySafeLogRepository;
import com.changban.safety.repository.HelpLogRepository;
import com.changban.schedule.entity.ImportantDate;
import com.changban.schedule.repository.ImportantDateRepository;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 只在显式启用演示数据的开发环境中初始化空库。 */
@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "app", name = "seed-demo-data", havingValue = "true")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final HealthRecordRepository healthRecordRepository;
    private final ReminderRepository reminderRepository;
    private final FamilyBindRepository familyBindRepository;
    private final SleepLogRepository sleepLogRepository;
    private final WeightLogRepository weightLogRepository;
    private final Spo2LogRepository spo2LogRepository;
    private final FamilyMessageRepository familyMessageRepository;
    private final ImportantDateRepository importantDateRepository;
    private final HelpLogRepository helpLogRepository;
    private final DailySafeLogRepository dailySafeLogRepository;
    private final ExerciseLogRepository exerciseLogRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() != 0) {
            return;
        }
        User elder1 = user("zhangsan", "张三", "13800138001", "ROLE_ELDER", "MALE");
        User elder2 = user("lisi", "李四", "13800138002", "ROLE_ELDER", "FEMALE");
        User family1 = user("zhangxiaowei", "张小伟", "13800138003", "ROLE_FAMILY", "MALE");
        User family2 = user("lixiaohong", "李小红", "13800138004", "ROLE_FAMILY", "FEMALE");
        user("test1", "测试用户 1", "13800138005", "ROLE_ELDER", "MALE");
        user("test2", "测试用户 2", "13800138006", "ROLE_FAMILY", "FEMALE");
        User elder3 = user("daming", "大明", "13800138009", "ROLE_ELDER", "MALE");
        User family3 = user("xiaoming", "小明", "13800138010", "ROLE_FAMILY", "MALE");

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        bind(elder1, family1, now);
        bind(elder2, family2, now);
        bind(elder3, family3, now);

        Long id = elder1.getId();
        measurements(id, elder3.getId(), today);
        dailyRecords(id, today);
        steps(elder3.getId(), today, 3600, null);
        reminder(id, "降压药", LocalTime.of(8, 0), "1 片");
        reminder(id, "阿司匹林", LocalTime.of(20, 0), "1 片");
        reminder(elder3.getId(), "二甲双胍", LocalTime.of(7, 30), "随餐 1 片");
        reminder(elder3.getId(), "钙片", LocalTime.of(21, 0), "1 片");

        message(id, family1, now.minusDays(1).withHour(10).withMinute(20), "爸，周末我过来吃饭，大概周六中午到。");
        message(id, elder1, now.minusDays(1).withHour(15).withMinute(5), "好的，我和你妈说好了，路上注意安全。");
        message(id, family1, now.minusHours(3), "降压药我帮您在网上续好了，注意查收短信。");
        importantDate(id, "生日", null, 10, 18);
        LocalDate next = today.plusWeeks(2);
        importantDate(id, "医院复诊", next.getYear(), next.getMonthValue(), next.getDayOfMonth());
        importantDate(id, "重阳节", null, 10, 29);
        help(id, now.minusDays(4).withHour(16).withMinute(10), "DONE");
        help(id, now.minusHours(2).withMinute(0), "pending");
        checkin(id, now);
        checkin(id, today.minusDays(1).atTime(7, 50));
    }

    private User user(String username, String name, String phone, String role, String gender) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setName(name);
        user.setPhone(phone);
        user.setRole(role);
        user.setGender(gender);
        return userRepository.save(user);
    }

    private void bind(User elder, User family, LocalDateTime now) {
        FamilyBind bind = new FamilyBind();
        bind.setElderId(elder.getId());
        bind.setFamilyId(family.getId());
        bind.setStatus("BOUND");
        bind.setCreateTime(now);
        familyBindRepository.save(bind);
    }

    private void measurements(Long first, Long second, LocalDate today) {
        for (int i = 0; i < 7; i++) {
            LocalDate date = today.minusDays(i);
            bloodPressure(first, date, 120 + i, 80 + i / 2);
            bloodPressure(second, date, 128 + i % 3, 78 + i % 2);
        }
        for (int i = 0; i < 5; i++) {
            LocalDate date = today.minusDays(i * 2L);
            reading(first, date, "GLUCOSE", new BigDecimal("5." + i), "mmol/L");
            reading(first, date, "HEART_RATE", BigDecimal.valueOf(70 + i), "bpm");
        }
    }

    private void bloodPressure(Long id, LocalDate date, int systolic, int diastolic) {
        HealthRecord bp = new HealthRecord();
        bp.setUserId(id);
        bp.setRecordDate(date);
        bp.setType("BP");
        bp.setSystolic(systolic);
        bp.setDiastolic(diastolic);
        healthRecordRepository.save(bp);
    }

    private void reading(Long id, LocalDate date, String type, BigDecimal value, String unit) {
        HealthRecord record = new HealthRecord();
        record.setUserId(id);
        record.setRecordDate(date);
        record.setType(type);
        record.setValue(value);
        record.setUnit(unit);
        healthRecordRepository.save(record);
    }

    private void dailyRecords(Long id, LocalDate today) {
        int[] steps = { 4200, 5100, 3800, 6200, 4500, 5800, 4900 };
        int[] minutes = { 390, 420, 405, 360, 450, 400, 380 };
        int[] qualities = { 4, 3, 4, 2, 4, 3, 4 };
        int[] wakes = { 1, 2, 1, 3, 0, 1, 1 };
        String[] kg = { "65.20", "65.00", "65.40", "65.10", "64.90", "65.30", "65.15" };
        int[] spo2 = { 97, 98, 96, 97, 99, 98, 97 };
        for (int i = 0; i < steps.length; i++) {
            LocalDate date = today.minusDays(i);
            steps(id, date, steps[i], i == 0 ? "晚饭后散步" : null);

            SleepLog sleep = new SleepLog();
            sleep.setUserId(id);
            sleep.setLogDate(date);
            sleep.setSleepMinutes(minutes[i]);
            sleep.setQuality(qualities[i]);
            sleep.setWakeTimes(wakes[i]);
            sleepLogRepository.save(sleep);

            WeightLog weight = new WeightLog();
            weight.setUserId(id);
            weight.setLogDate(date);
            weight.setWeightKg(new BigDecimal(kg[i]));
            weightLogRepository.save(weight);

            Spo2Log oxygen = new Spo2Log();
            oxygen.setUserId(id);
            oxygen.setLogDate(date);
            oxygen.setSpo2(spo2[i]);
            spo2LogRepository.save(oxygen);
        }
    }

    private void steps(Long id, LocalDate date, int count, String note) {
        ExerciseLog exercise = new ExerciseLog();
        exercise.setUserId(id);
        exercise.setLogDate(date);
        exercise.setSteps(count);
        exercise.setNote(note);
        exerciseLogRepository.save(exercise);
    }

    private void reminder(Long id, String name, LocalTime time, String dosage) {
        Reminder reminder = new Reminder();
        reminder.setUserId(id);
        reminder.setMedicineName(name);
        reminder.setReminderTime(time);
        reminder.setDosage(dosage);
        reminderRepository.save(reminder);
    }

    private void message(Long id, User sender, LocalDateTime time, String text) {
        FamilyMessage message = new FamilyMessage();
        message.setElderId(id);
        message.setSenderUserId(sender.getId());
        message.setSenderRole(sender.getRole());
        message.setCreatedAt(time);
        message.setContent(text);
        familyMessageRepository.save(message);
    }

    private void importantDate(Long id, String title, Integer year, int month, int day) {
        ImportantDate date = new ImportantDate();
        date.setUserId(id);
        date.setTitle(title);
        date.setEventYear(year);
        date.setEventMonth(month);
        date.setEventDay(day);
        importantDateRepository.save(date);
    }

    private void help(Long id, LocalDateTime time, String status) {
        HelpLog help = new HelpLog();
        help.setUserId(id);
        help.setCreateTime(time);
        help.setStatus(status);
        helpLogRepository.save(help);
    }

    private void checkin(Long id, LocalDateTime time) {
        DailySafeLog log = new DailySafeLog();
        log.setUserId(id);
        log.setLogDate(time.toLocalDate());
        log.setCheckinTime(time);
        log.setCreateTime(time);
        log.setType("MANUAL");
        log.setStatus("COMPLETED");
        dailySafeLogRepository.save(log);
    }
}
