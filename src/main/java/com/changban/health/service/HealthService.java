package com.changban.health.service;

import com.changban.common.exception.BadRequestException;
import com.changban.common.service.AccessControlService;
import com.changban.common.util.SecurityUtil;
import com.changban.health.dto.CreateHealthRecordRequest;
import com.changban.health.entity.BpRecord;
import com.changban.health.entity.HealthRecord;
import com.changban.health.repository.BpRecordRepository;
import com.changban.health.repository.HealthRecordRepository;
import com.changban.health.util.HealthDateRange;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class HealthService {

    private final BpRecordRepository bpRecordRepository;
    private final SecurityUtil securityUtil;
    private final HealthRecordRepository healthRecordRepository;
    private final AccessControlService accessControlService;

    public List<BpRecord> getBpRecords(Long userId) {
        accessControlService.checkAccess(userId);
        return bpRecordRepository.findByUserIdOrderByRecordDateDesc(userId);
    }

    public List<HealthRecord> getHealthRecords(
            Long userId, String type, String range, String startDate, String endDate) {
        accessControlService.checkAccess(userId);
        HealthDateRange dates = HealthDateRange.resolve(range, startDate, endDate);
        return healthRecordRepository.findByUserIdAndTypeAndRecordDateBetweenOrderByRecordDateAscIdAsc(
                userId, type, dates.start(), dates.end());
    }

    @Transactional
    public HealthRecord addHealthRecord(CreateHealthRecordRequest request) {
        Long userId = request.userId() == null ? securityUtil.getCurrentUserId() : request.userId();
        accessControlService.checkAccess(userId);
        HealthRecord record = new HealthRecord();
        record.setUserId(userId);
        record.setRecordDate(request.recordDate() == null ? LocalDate.now() : request.recordDate());
        record.setType(request.type());
        switch (request.type()) {
            case "BP" -> {
                if (request.systolic() == null || request.diastolic() == null || request.value() != null) {
                    throw new BadRequestException("血压记录需要收缩压和舒张压");
                }
                checkUnit(request.unit(), "mmHg");
                record.setSystolic(request.systolic());
                record.setDiastolic(request.diastolic());
                record.setUnit("mmHg");
            }
            case "GLUCOSE", "HEART_RATE" -> {
                if (request.value() == null || request.systolic() != null || request.diastolic() != null) {
                    throw new BadRequestException("请填写对应指标的测量值");
                }
                String unit = "GLUCOSE".equals(request.type()) ? "mmol/L" : "bpm";
                checkUnit(request.unit(), unit);
                record.setValue(request.value());
                record.setUnit(unit);
            }
            default -> throw new BadRequestException("请选择血压、血糖或心率");
        }
        return healthRecordRepository.save(record);
    }

    private static void checkUnit(String supplied, String expected) {
        if (supplied != null && !supplied.isBlank() && !expected.equals(supplied.trim())) {
            throw new BadRequestException("测量单位应为 " + expected);
        }
    }
}
