package com.changban.safety.service;

import com.changban.safety.entity.EmergencyContact;
import com.changban.safety.entity.HelpLog;
import com.changban.safety.entity.HelpNotificationLog;
import com.changban.safety.repository.EmergencyContactRepository;
import com.changban.safety.repository.HelpNotificationLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Records a simulation only. There is no SMS gateway, phone call or fallback hotline. */
@Service
public class EmergencyNotificationService {

    private final EmergencyContactRepository emergencyContactRepository;
    private final HelpNotificationLogRepository helpNotificationLogRepository;

    public EmergencyNotificationService(EmergencyContactRepository emergencyContactRepository,
                                        HelpNotificationLogRepository helpNotificationLogRepository) {
        this.emergencyContactRepository = emergencyContactRepository;
        this.helpNotificationLogRepository = helpNotificationLogRepository;
    }

    @Transactional
    public void notifyHelpCreated(HelpLog helpLog) {
        List<EmergencyContact> contacts = emergencyContactRepository
                .findByElderUserIdOrderByPriorityOrderAsc(helpLog.getUserId());

        int tier = 0;
        if (contacts.isEmpty()) {
            saveLog(helpLog.getId(), tier, null, null, "未设置紧急联系人，仅记录站内求助，未发送短信或拨打电话。");
            return;
        }
        for (EmergencyContact contact : contacts) {
            String phone = contact.getPhone();
            String maskedPhone = phone != null && phone.length() >= 4
                    ? "*******" + phone.substring(phone.length() - 4) : null;
            saveLog(helpLog.getId(), ++tier, contact.getDisplayName(), maskedPhone,
                    "已生成模拟通知记录，未发送短信或拨打电话。");
        }
    }

    private void saveLog(Long helpLogId, int tierIndex, String name, String phone, String message) {
        HelpNotificationLog log = new HelpNotificationLog();
        log.setHelpLogId(helpLogId);
        log.setTierIndex(tierIndex);
        log.setTargetName(name);
        log.setTargetPhone(phone);
        log.setStatus("SIMULATED_SENT");
        log.setMessage(message);
        log.setCreatedAt(LocalDateTime.now());
        helpNotificationLogRepository.save(log);
    }
}
