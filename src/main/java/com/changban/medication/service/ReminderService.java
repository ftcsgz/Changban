package com.changban.medication.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.exception.ForbiddenException;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.BusinessTime;
import com.changban.common.util.SecurityUtil;
import com.changban.medication.dto.ConfirmReminderRequest;
import com.changban.medication.dto.SaveReminderRequest;
import com.changban.medication.entity.Reminder;
import com.changban.medication.entity.ReminderConfirmation;
import com.changban.medication.repository.ReminderConfirmationRepository;
import com.changban.medication.repository.ReminderRepository;
import com.changban.realtime.service.FamilyChange;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@lombok.RequiredArgsConstructor
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final ReminderConfirmationRepository confirmations;
    private final SecurityUtil securityUtil;
    private final ReminderParseService reminderParseService;
    private final AccessControlService accessControlService;
    private final ApplicationEventPublisher events;

    public Map<String, Object> parseReminderPreview(Map<String, String> body) {
        if (!"ROLE_ELDER".equals(securityUtil.getCurrentUserRole())) {
            throw new ForbiddenException("仅长辈可使用解析预览");
        }
        String text = body != null ? body.get("text") : null;
        return reminderParseService.parse(text);
    }

    public List<Reminder> getReminders(Long userId) {
        accessControlService.checkAccess(userId);
        return reminderRepository.findByUserIdOrderByReminderTimeAscIdAsc(userId);
    }

    @Transactional
    public Reminder addReminder(SaveReminderRequest request) {
        Reminder reminder;
        String medicineName = request.medicineName().strip();
        String dosage = request.dosage() == null ? null : request.dosage().strip();
        if (request.id() == null) {
            accessControlService.checkAccess(request.userId());
            reminder = new Reminder();
            reminder.setUserId(request.userId());
        } else {
            reminder = ownedReminder(request.id());
            if (!request.userId().equals(reminder.getUserId())) {
                throw new ForbiddenException("不能更改提醒所属的长辈");
            }
            if (differsFromDisplayedReminder(reminder, request.expected())) {
                throw new BadRequestException("提醒已在其他设备更新，请重新核对");
            }
            // Compare after locking the same row used by markReminderTaken, including stale edit forms.
            if (LocalDate.now(BusinessTime.ZONE).equals(reminder.getLastTakenDate())) {
                String savedDosage = reminder.getDosage() == null ? "" : reminder.getDosage().strip();
                if (reminder.getMedicineName() == null || !medicineName.equals(reminder.getMedicineName().strip())
                        || (dosage != null && !dosage.equals(savedDosage))) {
                    throw new BadRequestException("今天已确认服药，只能修改提醒时间，不能更改药名或剂量");
                }
                reminder.setReminderTime(request.reminderTime());
                reminderChanged(reminder, "updated");
                return reminder;
            }
        }
        reminder.setMedicineName(medicineName);
        reminder.setReminderTime(request.reminderTime());
        if (dosage != null) {
            reminder.setDosage(dosage);
        }
        Reminder saved = reminderRepository.save(reminder);
        reminderChanged(saved, request.id() == null ? "created" : "updated");
        return saved;
    }

    @Transactional
    public Map<String, String> deleteReminder(Long id) {
        Reminder reminder = ownedReminder(id);
        reminderRepository.delete(reminder);
        reminderChanged(reminder, "deleted");
        return Map.of("message", "删除成功");
    }

    @Transactional
    public Reminder markReminderTaken(Long id, ConfirmReminderRequest displayed) {
        Reminder reminder = ownedReminder(id);
        // Legacy clients submit no body. New clients confirm the exact item they saw.
        if (differsFromDisplayedReminder(reminder, displayed)) {
            throw new BadRequestException("用药提醒已变更，请刷新后核对药名、剂量和时间再确认");
        }
        LocalDateTime confirmedAt = LocalDateTime.now(BusinessTime.ZONE);
        LocalDate today = confirmedAt.toLocalDate();
        if (!today.equals(reminder.getLastTakenDate())) {
            reminder.setLastTakenDate(today);
            confirmations.save(new ReminderConfirmation(reminder, securityUtil.getCurrentUserId(), confirmedAt));
            reminderChanged(reminder, "taken");
        }
        return reminder;
    }

    private static boolean differsFromDisplayedReminder(Reminder reminder, ConfirmReminderRequest displayed) {
        return displayed != null && (!Objects.equals(displayed.medicineName(), reminder.getMedicineName())
                || !Objects.equals(displayed.reminderTime(), reminder.getReminderTime())
                || !Objects.toString(displayed.dosage(), "").equals(Objects.toString(reminder.getDosage(), "")));
    }

    private void reminderChanged(Reminder reminder, String action) {
        events.publishEvent(FamilyChange.care("reminder", reminder.getUserId(), securityUtil.getCurrentUserId(), action));
    }

    private Reminder ownedReminder(Long id) {
        Reminder reminder = reminderRepository.findForUpdateById(id)
                .orElseThrow(() -> new BadRequestException("提醒不存在"));
        accessControlService.checkAccess(reminder.getUserId());
        return reminder;
    }

}
