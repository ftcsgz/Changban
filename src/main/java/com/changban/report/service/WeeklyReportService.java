package com.changban.report.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.BusinessTime;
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
import com.changban.medication.repository.ReminderConfirmationRepository;
import com.changban.notification.service.InboxService;
import com.changban.report.dto.WeeklyReport;
import com.changban.report.dto.WeeklyReport.Confirmation;
import com.changban.report.dto.WeeklyReport.Metric;
import com.changban.report.entity.WeeklyReportIssue;
import com.changban.report.repository.WeeklyReportRepository;
import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.repository.DailySafeLogRepository;
import com.changban.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class WeeklyReportService {
    static final ZoneId ZONE = BusinessTime.ZONE;
    private final AccessControlService access;
    private final UserRepository users;
    private final InboxService inbox;
    private final WeeklyReportRepository reports;
    private final ReminderConfirmationRepository confirmations;
    private final DailySafeLogRepository checkins;
    private final HealthRecordRepository measurements;
    private final SleepLogRepository sleep;
    private final ExerciseLogRepository exercise;
    private final WeightLogRepository weight;
    private final Spo2LogRepository spo2;

    static LocalDate lastCompleteWeek(LocalDate today) {
        return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
    }

    @Transactional(readOnly = true)
    public WeeklyReport read(Long elderId, LocalDate requested) {
        access.checkAccess(elderId);
        LocalDate latest = lastCompleteWeek(LocalDate.now(ZONE));
        LocalDate start = requested == null ? latest : requested;
        if (start.getDayOfWeek() != DayOfWeek.MONDAY || start.isAfter(latest) || start.getYear() < 1000) {
            throw new BadRequestException("请选择已结束的一周，并用周一的日期查询");
        }
        LocalDateTime issuedAt = reports.findByUserIdAndWeekStart(elderId, start)
                .map(WeeklyReportIssue::getIssuedAt).orElse(null);
        return summarize(elderId, start, latest, issuedAt);
    }

    // Each household has its own transaction. Concurrent schedulers cannot issue two copies.
    @Transactional
    public void issue(Long elderId, LocalDate start) {
        var user = users.findForUpdateById(elderId);
        if (user.isEmpty() || !"ROLE_ELDER".equals(user.get().getRole())
                || reports.findByUserIdAndWeekStart(elderId, start).isPresent()) return;
        LocalDateTime now = LocalDateTime.now(ZONE);
        if (!summarize(elderId, start, start, now).hasData()) return;
        reports.save(new WeeklyReportIssue(elderId, start, now));
        inbox.publishWeekly(elderId, start);
    }

    private WeeklyReport summarize(Long id, LocalDate start, LocalDate latest, LocalDateTime issuedAt) {
        LocalDate end = start.plusDays(6);
        long checked = checkins.findByUserIdAndLogDateBetweenOrderByLogDateDescCheckinTimeDesc(id, start, end)
                .stream().filter(row -> "COMPLETED".equals(row.getStatus()))
                .map(DailySafeLog::getLogDate).distinct().count();
        var help = reports.helpStatuses(id, start.atStartOfDay(), start.plusWeeks(1).atStartOfDay());
        var taken = confirmations.findByUserIdAndConfirmedDateBetweenOrderByConfirmedAtDescIdDesc(id, start, end)
                .stream().map(row -> new Confirmation(row.getConfirmedAt(), !id.equals(row.getConfirmedBy()),
                        row.getMedicineName(), row.getDosage(), row.getReminderTime())).toList();

        var bp = records(id, "BP", start, end);
        var glucose = records(id, "GLUCOSE", start, end);
        var pulse = records(id, "HEART_RATE", start, end);
        // Exclude incomplete pairs and incompatible units. Legacy rows may predate validation.
        var pairs = bp.stream().filter(row -> "mmHg".equals(row.getUnit())
                && row.getSystolic() != null && row.getDiastolic() != null).toList();
        var sugars = glucose.stream().filter(row -> "mmol/L".equals(row.getUnit()) && row.getValue() != null).toList();
        var rates = pulse.stream().filter(row -> "bpm".equals(row.getUnit()) && row.getValue() != null).toList();
        int excluded = bp.size() + glucose.size() + pulse.size() - pairs.size() - sugars.size() - rates.size();

        var metrics = List.of(
                metric("systolic", "mmHg", start, pairs, HealthRecord::getRecordDate, HealthRecord::getSystolic),
                metric("diastolic", "mmHg", start, pairs, HealthRecord::getRecordDate, HealthRecord::getDiastolic),
                metric("glucose", "mmol/L", start, sugars, HealthRecord::getRecordDate, HealthRecord::getValue),
                metric("heartRate", "bpm", start, rates, HealthRecord::getRecordDate, HealthRecord::getValue),
                metric("sleepMinutes", "分钟", start, sleep.findByUserIdAndLogDateBetweenOrderByLogDateDesc(id, start, end),
                        SleepLog::getLogDate, SleepLog::getSleepMinutes),
                metric("steps", "步", start, exercise.findByUserIdAndLogDateBetweenOrderByLogDateDesc(id, start, end),
                        ExerciseLog::getLogDate, ExerciseLog::getSteps),
                metric("weight", "kg", start, weight.findByUserIdAndLogDateBetweenOrderByLogDateDesc(id, start, end),
                        WeightLog::getLogDate, WeightLog::getWeightKg),
                metric("spo2", "%", start, spo2.findByUserIdAndLogDateBetweenOrderByLogDateDesc(id, start, end),
                        Spo2Log::getLogDate, Spo2Log::getSpo2));
        boolean hasData = checked > 0 || !help.isEmpty() || !taken.isEmpty()
                || metrics.stream().anyMatch(metric -> metric.count() > 0);
        LocalDate previous = start.minusWeeks(1);
        return new WeeklyReport(id, start, end, previous.getYear() < 1000 ? null : previous,
                start.isBefore(latest) ? start.plusWeeks(1) : null, issuedAt, hasData,
                checked, help.size(), help.stream().filter("pending"::equals).count(),
                taken.size(), taken.stream().filter(Confirmation::byFamily).count(), taken, metrics, excluded);
    }

    private List<HealthRecord> records(Long id, String type, LocalDate start, LocalDate end) {
        return measurements.findByUserIdAndTypeAndRecordDateBetweenOrderByRecordDateAscIdAsc(id, type, start, end);
    }

    private static <T> Metric metric(String key, String unit, LocalDate start, List<T> rows,
                                     Function<T, LocalDate> date, Function<T, Number> value) {
        var values = new ArrayList<BigDecimal>();
        var byDay = new TreeMap<LocalDate, List<BigDecimal>>();
        for (T row : rows) {
            Number raw = value.apply(row);
            if (raw == null) continue;
            var n = new BigDecimal(raw.toString());
            values.add(n);
            byDay.computeIfAbsent(date.apply(row), ignored -> new ArrayList<>()).add(n);
        }
        var trend = new ArrayList<WeeklyReport.Point>();
        if (List.of("systolic", "diastolic", "glucose", "weight").contains(key)) {
            // Keep the seven dates, including gaps. A missing observation is never a zero.
            for (int i = 0; i < 7; i++) {
                LocalDate day = start.plusDays(i);
                trend.add(new WeeklyReport.Point(day, mean(byDay.get(day), 2)));
            }
        }
        BigDecimal average = switch (key) {
            case "heartRate" -> mean(values, 1);
            case "steps", "sleepMinutes" -> mean(values, 0);
            default -> null;
        };
        BigDecimal total = "steps".equals(key) && !values.isEmpty()
                ? values.stream().reduce(BigDecimal.ZERO, BigDecimal::add) : null;
        BigDecimal change = "weight".equals(key) && byDay.size() >= 2
                ? byDay.lastEntry().getValue().get(0).subtract(byDay.firstEntry().getValue().get(0)) : null;
        return new Metric(key, unit, byDay.size(), values.size(),
                values.stream().min(BigDecimal::compareTo).orElse(null),
                values.stream().max(BigDecimal::compareTo).orElse(null), average, total, change, trend);
    }

    private static BigDecimal mean(List<BigDecimal> values, int scale) {
        if (values == null || values.isEmpty()) return null;
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), scale, RoundingMode.HALF_UP);
    }
}
