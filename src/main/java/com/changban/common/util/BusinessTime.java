package com.changban.common.util;

import java.time.ZoneId;

/** Calendar boundaries shared by reminders and the weekly report. */
public final class BusinessTime {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private BusinessTime() {}
}
