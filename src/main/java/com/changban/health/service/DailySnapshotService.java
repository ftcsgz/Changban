package com.changban.health.service;

import com.changban.health.entity.ExerciseLog;
import com.changban.health.entity.SleepLog;
import com.changban.health.entity.Spo2Log;
import com.changban.health.entity.WeightLog;
import com.changban.health.repository.ExerciseLogRepository;
import com.changban.health.repository.SleepLogRepository;
import com.changban.health.repository.Spo2LogRepository;
import com.changban.health.repository.WeightLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** 汇总指定日期的步数、睡眠、体重和血氧。缺失值保留 null，与实际记录的 0 区分。 */
@Service
@RequiredArgsConstructor
public class DailySnapshotService {

    private final ExerciseLogRepository exerciseLogRepository;
    private final SleepLogRepository sleepLogRepository;
    private final WeightLogRepository weightLogRepository;
    private final Spo2LogRepository spo2LogRepository;

    public Map<String, Object> read(Long userId, LocalDate date) {
        Map<String, Object> dailySnapshot = new LinkedHashMap<>();
        dailySnapshot.put("steps", exerciseLogRepository.findByUserIdAndLogDate(userId, date)
                .map(ExerciseLog::getSteps).orElse(null));
        dailySnapshot.put("sleepMinutes", sleepLogRepository.findByUserIdAndLogDate(userId, date)
                .map(SleepLog::getSleepMinutes).orElse(null));
        dailySnapshot.put("weightKg", weightLogRepository.findByUserIdAndLogDate(userId, date)
                .map(WeightLog::getWeightKg).orElse(null));
        dailySnapshot.put("spo2", spo2LogRepository.findByUserIdAndLogDate(userId, date)
                .map(Spo2Log::getSpo2).orElse(null));
        return dailySnapshot;
    }
}
