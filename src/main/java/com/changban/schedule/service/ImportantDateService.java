package com.changban.schedule.service;

import com.changban.common.exception.ResourceNotFoundException;
import com.changban.common.service.AccessControlService;
import com.changban.schedule.dto.CreateImportantDateRequest;
import com.changban.schedule.dto.ImportantDateView;
import com.changban.schedule.dto.UpdateImportantDateRequest;
import com.changban.schedule.entity.ImportantDate;
import com.changban.schedule.repository.ImportantDateRepository;
import org.springframework.stereotype.Service;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ImportantDateService {

    private final ImportantDateRepository importantDateRepository;
    private final AccessControlService accessControlService;

    public ImportantDateService(
            ImportantDateRepository importantDateRepository,
            AccessControlService accessControlService) {
        this.importantDateRepository = importantDateRepository;
        this.accessControlService = accessControlService;
    }

    public List<ImportantDateView> list(Long userId) {
        accessControlService.checkAccess(userId);
        LocalDate today = LocalDate.now();
        return importantDateRepository.findByUserIdOrderByEventMonthAscEventDayAsc(userId).stream()
                .map(e -> toView(e, today))
                .sorted(Comparator.comparingInt(ImportantDateService::sortKey))
                .toList();
    }

    private static int sortKey(ImportantDateView v) {
        int d = v.getDaysUntilNext();
        if (d < 0) {
            return 10_000 - d;
        }
        return d;
    }

    public ImportantDateView create(CreateImportantDateRequest req) {
        accessControlService.checkAccess(req.getUserId());
        validateDay(req.getEventMonth(), req.getEventDay(), req.getEventYear());
        ImportantDate e = new ImportantDate();
        e.setUserId(req.getUserId());
        e.setTitle(req.getTitle().trim());
        e.setEventMonth(req.getEventMonth());
        e.setEventDay(req.getEventDay());
        e.setEventYear(req.getEventYear());
        e = importantDateRepository.save(e);
        return toView(e, LocalDate.now());
    }

    public ImportantDateView update(Long id, UpdateImportantDateRequest req) {
        ImportantDate e = importantDateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("记录不存在"));
        accessControlService.checkAccess(e.getUserId());
        if (req.getTitle() != null && !req.getTitle().isBlank()) {
            e.setTitle(req.getTitle().trim());
        }
        if (req.getEventMonth() != null) {
            e.setEventMonth(req.getEventMonth());
        }
        if (req.getEventDay() != null) {
            e.setEventDay(req.getEventDay());
        }
        if (Boolean.TRUE.equals(req.getClearYear())) {
            e.setEventYear(null);
        } else if (req.getEventYear() != null) {
            e.setEventYear(req.getEventYear());
        }
        validateDay(e.getEventMonth(), e.getEventDay(), e.getEventYear());
        e = importantDateRepository.save(e);
        return toView(e, LocalDate.now());
    }

    public Map<String, String> delete(Long id) {
        ImportantDate e = importantDateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("记录不存在"));
        accessControlService.checkAccess(e.getUserId());
        importantDateRepository.deleteById(id);
        Map<String, String> m = new HashMap<>();
        m.put("message", "删除成功");
        return m;
    }

    private void validateDay(int month, int day, Integer year) {
        try {
            if (year != null) {
                LocalDate.of(year, month, day);
            } else {
                MonthDay.of(month, day);
            }
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("日期不合法");
        }
    }

    private ImportantDateView toView(ImportantDate e, LocalDate today) {
        boolean annual = e.getEventYear() == null;
        int days = daysUntil(today, e);
        String dateLabel;
        if (e.getEventYear() != null) {
            dateLabel = e.getEventYear() + "年" + e.getEventMonth() + "月" + e.getEventDay() + "日";
        } else {
            dateLabel = "每年 " + e.getEventMonth() + "月" + e.getEventDay() + "日";
        }
        return ImportantDateView.builder()
                .id(e.getId())
                .userId(e.getUserId())
                .title(e.getTitle())
                .eventMonth(e.getEventMonth())
                .eventDay(e.getEventDay())
                .eventYear(e.getEventYear())
                .annual(annual)
                .daysUntilNext(days)
                .dateLabel(dateLabel)
                .build();
    }

    private static int daysUntil(LocalDate today, ImportantDate e) {
        if (e.getEventYear() != null) {
            LocalDate once = safeDate(e.getEventYear(), e.getEventMonth(), e.getEventDay());
            return (int) ChronoUnit.DAYS.between(today, once);
        }
        LocalDate next = nextAnnualOccurrence(today, e.getEventMonth(), e.getEventDay());
        return (int) ChronoUnit.DAYS.between(today, next);
    }

    private static LocalDate safeDate(int y, int m, int d) {
        try {
            return LocalDate.of(y, m, d);
        } catch (DateTimeException ex) {
            return LocalDate.of(y, m, 28);
        }
    }

    private static LocalDate nextAnnualOccurrence(LocalDate today, int m, int d) {
        int y = today.getYear();
        LocalDate candidate = safeDate(y, m, d);
        if (!candidate.isBefore(today)) {
            return candidate;
        }
        return safeDate(y + 1, m, d);
    }
}
