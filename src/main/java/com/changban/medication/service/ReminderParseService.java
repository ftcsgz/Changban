package com.changban.medication.service;

import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 将自然语言用药提醒解析为结构化字段（规则引擎，不接外网大模型，避免泄露与费用）。
 */
@Service
public class ReminderParseService {

    private static final Pattern TIME_COLON = Pattern.compile("(\\d{1,2})\\s*[:：]\\s*(\\d{1,2})");
    private static final Pattern TIME_DIAN = Pattern.compile("(早上|上午|中午|下午|晚上|凌晨|夜间)?\\s*(\\d{1,2})\\s*[点时]");
    private static final Pattern DOSAGE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(片|粒|支|毫升|mg|毫克)?");
    private static final Pattern MED_AFTER_CHI = Pattern.compile("吃\\s*([^，。；;\\s]+?)(?:片|粒|药|，|。|$)");
    private static final Pattern MED_BEFORE_YAO = Pattern.compile("([^，。；;\\s]{1,16})药");

    public Map<String, Object> parse(String raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            out.put("ok", false);
            out.put("error", "内容为空");
            return out;
        }
        String text = raw.trim();
        if (text.length() > 500) {
            out.put("ok", false);
            out.put("error", "内容过长");
            return out;
        }

        LocalTime time = extractTime(text);
        String medicine = extractMedicine(text);
        String dosage = extractDosage(text);

        if (medicine == null || medicine.isBlank()) {
            medicine = "药品";
        }
        if (time == null) {
            time = LocalTime.of(8, 0);
            out.put("timeGuess", true);
        } else {
            out.put("timeGuess", false);
        }
        if (dosage == null || dosage.isBlank()) {
            dosage = "按医嘱";
        }

        out.put("ok", true);
        out.put("medicineName", medicine.trim());
        out.put("reminderTime", time.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        out.put("dosage", dosage);
        out.put("confidence", calcConfidence(text, time));
        return out;
    }

    private LocalTime extractTime(String text) {
        Matcher m1 = TIME_COLON.matcher(text);
        if (m1.find()) {
            int h = Integer.parseInt(m1.group(1));
            int min = Integer.parseInt(m1.group(2));
            if (h >= 0 && h <= 23 && min >= 0 && min <= 59) {
                return LocalTime.of(h, min);
            }
        }
        Matcher m2 = TIME_DIAN.matcher(text);
        if (m2.find()) {
            int h = Integer.parseInt(m2.group(2));
            String ap = m2.group(1);
            if (ap != null) {
                if (ap.contains("下午") || ap.contains("晚上") || ap.contains("夜间")) {
                    if (h < 12) h += 12;
                }
                if (ap.contains("凌晨") && h == 12) h = 0;
            }
            if (h >= 0 && h <= 23) {
                return LocalTime.of(h, 0);
            }
        }
        return null;
    }

    private String extractMedicine(String text) {
        Matcher m1 = MED_AFTER_CHI.matcher(text);
        if (m1.find()) {
            return cleanMed(m1.group(1));
        }
        Matcher m2 = MED_BEFORE_YAO.matcher(text);
        if (m2.find()) {
            return cleanMed(m2.group(1)) + "药";
        }
        return null;
    }

    private String cleanMed(String s) {
        if (s == null) return "";
        return s.replaceAll("^(的|一下|个|这|那)+", "").trim();
    }

    private String extractDosage(String text) {
        Matcher m = DOSAGE.matcher(text);
        if (m.find()) {
            return m.group(1) + (m.group(2) != null ? m.group(2) : "");
        }
        return null;
    }

    private String calcConfidence(String text, LocalTime time) {
        boolean hasTime = TIME_COLON.matcher(text).find() || TIME_DIAN.matcher(text).find();
        boolean hasMed = MED_AFTER_CHI.matcher(text).find() || MED_BEFORE_YAO.matcher(text).find();
        if (hasTime && hasMed) return "high";
        if (hasTime || hasMed) return "medium";
        return "low";
    }
}
