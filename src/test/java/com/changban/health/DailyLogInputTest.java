package com.changban.health;

import com.changban.health.dto.CreateExerciseLogRequest;
import com.changban.health.dto.CreateSleepLogRequest;
import com.changban.health.dto.CreateSpo2LogRequest;
import com.changban.health.dto.CreateWeightLogRequest;
import com.changban.health.util.DailyLogInput;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class DailyLogInputTest {

    @Test
    void missingDateDefaultsToTodayAndOnlyFutureDatesFail() {
        LocalDate today = LocalDate.now();
        assertThat(DailyLogInput.dateOrToday(null)).isBetween(today, LocalDate.now());
        assertThat(DailyLogInput.dateOrToday(today)).isEqualTo(today);
        assertThat(DailyLogInput.dateOrToday(today.minusDays(1))).isEqualTo(today.minusDays(1));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DailyLogInput.dateOrToday(LocalDate.now().plusDays(1)))
                .withMessage("不能记录未来日期");
    }

    @Test
    void notesPreserveMissingValuesAndTrimBeforeCapping() {
        assertThat(DailyLogInput.note(null)).isNull();
        assertThat(DailyLogInput.note(" \t ")).isEmpty();
        assertThat(DailyLogInput.note("  晨练  ")).isEqualTo("晨练");
        assertThat(DailyLogInput.note("  " + "走".repeat(201))).isEqualTo("走".repeat(200));
    }

    @Test
    void requestValidationChecksRawLengthBeforeTrimming() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            String text = "记".repeat(200);
            for (Class<?> type : List.of(CreateExerciseLogRequest.class, CreateSleepLogRequest.class,
                    CreateSpo2LogRequest.class, CreateWeightLogRequest.class)) {
                assertThat(validator.validateValue(type, "note", null)).as(type.getSimpleName()).isEmpty();
                assertThat(validator.validateValue(type, "note", text)).as(type.getSimpleName()).isEmpty();
                assertThat(validator.validateValue(type, "note", text + " ")).as(type.getSimpleName()).hasSize(1);
            }
        }
    }

    @Test
    void allFourMeasurementsAreRequiredAndAcceptInclusiveLimits() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            checkMeasurement(validator, CreateExerciseLogRequest.class, "steps", -1, 0, 100_000, 100_001);
            checkMeasurement(validator, CreateSleepLogRequest.class, "sleepMinutes", -1, 0, 1440, 1441);
            checkMeasurement(validator, CreateSpo2LogRequest.class, "spo2", 69, 70, 100, 101);
            checkMeasurement(validator, CreateWeightLogRequest.class, "weightKg",
                    new BigDecimal("19.99"), new BigDecimal("20.00"),
                    new BigDecimal("200.00"), new BigDecimal("200.01"));
        }
    }

    private void checkMeasurement(Validator validator, Class<?> type, String field,
                                  Number below, Number min, Number max, Number above) {
        assertThat(validator.validateValue(type, field, null)).as(field).hasSize(1);
        assertThat(validator.validateValue(type, field, below)).as(field).hasSize(1);
        assertThat(validator.validateValue(type, field, min)).as(field).isEmpty();
        assertThat(validator.validateValue(type, field, max)).as(field).isEmpty();
        assertThat(validator.validateValue(type, field, above)).as(field).hasSize(1);
    }
}
