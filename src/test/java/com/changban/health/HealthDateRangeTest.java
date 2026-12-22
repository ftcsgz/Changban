package com.changban.health;

import com.changban.health.util.HealthDateRange;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HealthDateRangeTest {

    @Test
    void defaultWeekCoversSevenCalendarDatesIncludingToday() {
        HealthDateRange dates = HealthDateRange.resolve(null, null, null);
        assertEquals(6, ChronoUnit.DAYS.between(dates.start(), dates.end()));
        assertEquals(LocalDate.now(), dates.end());
    }

    @Test
    void customWindowTakesPrecedenceAndHandlesReversedDates() {
        HealthDateRange dates = HealthDateRange.resolve("month", "2023-02-18", "2023-02-01");
        assertEquals(LocalDate.of(2023, 2, 1), dates.start());
        assertEquals(LocalDate.of(2023, 2, 18), dates.end());
    }

    @Test
    void partialRangesAndUnsupportedPresetsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> HealthDateRange.resolve(null, "2023-01-01", null));
        assertThrows(IllegalArgumentException.class, () -> HealthDateRange.resolve("unknown", null, null));
    }
}
