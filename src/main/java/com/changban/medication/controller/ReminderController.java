package com.changban.medication.controller;

import com.changban.medication.dto.ConfirmReminderRequest;
import com.changban.medication.dto.SaveReminderRequest;
import com.changban.medication.entity.Reminder;
import com.changban.medication.service.ReminderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    /**
     * 自然语言用药提醒解析预览（仅长辈，文本不入库，需用户确认后再保存）。
     */
    @PostMapping("/reminders/parse-preview")
    public Map<String, Object> parseReminderPreview(@RequestBody Map<String, String> body) {
        return reminderService.parseReminderPreview(body);
    }

    @GetMapping("/reminders/{userId}")
    public List<Reminder> getReminders(@PathVariable Long userId) {
        return reminderService.getReminders(userId);
    }

    @PostMapping("/reminders")
    public Reminder addReminder(@Valid @RequestBody SaveReminderRequest reminder) {
        return reminderService.addReminder(reminder);
    }

    @DeleteMapping("/reminders/{id}")
    public Map<String, String> deleteReminder(@PathVariable Long id) {
        return reminderService.deleteReminder(id);
    }

    /**
     * 标记今日已服药（将 lastTakenDate 设为当前服务器日期；次日需重新标记）。
     */
    @PostMapping("/reminders/{id}/taken")
    public Reminder markReminderTaken(@PathVariable Long id,
                                       @RequestBody(required = false) ConfirmReminderRequest displayed) {
        return reminderService.markReminderTaken(id, displayed);
    }

}
