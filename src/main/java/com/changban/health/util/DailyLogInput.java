package com.changban.health.util;

import java.time.LocalDate;

/** 日记录的日期和备注规则。请求校验在去除首尾空格之前检查长度。 */
public final class DailyLogInput {

    public static final int NOTE_LIMIT = 200;

    private DailyLogInput() {
    }

    public static LocalDate dateOrToday(LocalDate date) {
        LocalDate today = LocalDate.now();
        if (date == null) {
            return today;
        }
        if (date.isAfter(today)) {
            throw new IllegalArgumentException("不能记录未来日期");
        }
        return date;
    }

    public static String note(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        return value.length() > NOTE_LIMIT ? value.substring(0, NOTE_LIMIT) : value;
    }
}
