package com.changban.schedule.service;

import com.changban.common.exception.ResourceNotFoundException;
import com.changban.common.service.AccessControlService;
import com.changban.schedule.dto.CreateScheduleRequest;
import com.changban.schedule.dto.UpdateScheduleRequest;
import com.changban.schedule.entity.DailySchedule;
import com.changban.schedule.repository.DailyScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class DailyScheduleService {

    private final DailyScheduleRepository dailyScheduleRepository;
    private final AccessControlService accessControlService;

    public DailyScheduleService(
            DailyScheduleRepository dailyScheduleRepository,
            AccessControlService accessControlService) {
        this.dailyScheduleRepository = dailyScheduleRepository;
        this.accessControlService = accessControlService;
    }

    public List<DailySchedule> listByDay(Long userId, LocalDate date) {
        accessControlService.checkAccess(userId);
        LocalDate d = date != null ? date : LocalDate.now();
        return dailyScheduleRepository.findByUserIdAndScheduleDateOrderByScheduledTimeAscIdAsc(userId, d);
    }

    public List<DailySchedule> listToday(Long userId) {
        return listByDay(userId, LocalDate.now());
    }

    public DailySchedule create(CreateScheduleRequest req) {
        accessControlService.checkAccess(req.getUserId());
        DailySchedule s = new DailySchedule();
        s.setUserId(req.getUserId());
        s.setScheduleDate(req.getScheduleDate() != null ? req.getScheduleDate() : LocalDate.now());
        s.setTitle(req.getTitle().trim());
        s.setScheduledTime(req.getScheduledTime());
        s.setCompleted(false);
        return dailyScheduleRepository.save(s);
    }

    @Transactional
    public DailySchedule update(Long id, UpdateScheduleRequest req) {
        DailySchedule s = ownedSchedule(id);
        if (req.getTitle() != null && !req.getTitle().isBlank()) {
            s.setTitle(req.getTitle().trim());
        }
        if (req.getScheduleDate() != null) {
            s.setScheduleDate(req.getScheduleDate());
        }
        if (Boolean.TRUE.equals(req.getClearScheduledTime())) {
            s.setScheduledTime(null);
        } else if (req.getScheduledTime() != null) {
            s.setScheduledTime(req.getScheduledTime());
        }
        if (Boolean.TRUE.equals(req.getCompleted())) {
            s.setCompleted(true);
            if (s.getCompletedAt() == null) {
                s.setCompletedAt(LocalDateTime.now());
            }
        } else if (Boolean.FALSE.equals(req.getCompleted())) {
            s.setCompleted(false);
            s.setCompletedAt(null);
        }
        return s;
    }

    @Transactional
    public DailySchedule complete(Long id) {
        DailySchedule s = ownedSchedule(id);
        if (!Boolean.TRUE.equals(s.getCompleted())) {
            s.setCompleted(true);
            s.setCompletedAt(LocalDateTime.now());
        }
        return s;
    }

    @Transactional
    public Map<String, String> delete(Long id) {
        dailyScheduleRepository.delete(ownedSchedule(id));
        return Map.of("message", "删除成功");
    }

    private DailySchedule ownedSchedule(Long id) {
        DailySchedule s = dailyScheduleRepository.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("日程不存在"));
        accessControlService.checkAccess(s.getUserId());
        return s;
    }
}
