package com.changban.health;

import com.changban.health.entity.ExerciseLog;
import com.changban.health.entity.SleepLog;
import com.changban.health.entity.Spo2Log;
import com.changban.health.entity.WeightLog;
import com.changban.health.repository.ExerciseLogRepository;
import com.changban.health.service.DailySnapshotService;
import com.changban.health.util.HealthDateRange;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties =
        "spring.datasource.url=jdbc:h2:mem:daily_logs;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(DailySnapshotService.class)
class DailyLogRepositoryTest {

    private static final LocalDate DAY = LocalDate.of(2024, 2, 29);

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ExerciseLogRepository exercises;

    @Autowired
    private DailySnapshotService snapshots;

    @Test
    void rangeIsInclusiveDescendingAndLimitedToOneUser() {
        exercise(1L, DAY.minusDays(1), 100);
        exercise(1L, DAY, 200);
        exercise(1L, DAY.plusDays(1), 300);
        exercise(1L, DAY.plusDays(2), 400);
        exercise(2L, DAY, 500);

        var dates = new HealthDateRange(DAY, DAY.plusDays(1));
        assertThat(exercises.findInRange(1L, dates)).extracting(ExerciseLog::getSteps)
                .containsExactly(300, 200);
    }

    @Test
    void snapshotKeepsMissingFieldsAndDistinguishesZeroFromNoEntry() {
        exercise(1L, DAY.minusDays(1), 400);
        exercise(2L, DAY, 500);
        var empty = snapshots.read(1L, DAY);
        assertThat(empty.keySet()).containsExactly("steps", "sleepMinutes", "weightKg", "spo2");
        assertThat(empty.values()).containsOnlyNulls();

        exercise(1L, DAY, 0);
        assertThat(snapshots.read(1L, DAY)).containsEntry("steps", 0).containsEntry("sleepMinutes", null);
    }

    @Test
    void snapshotReadsEachMeasurementFromItsOwnTable() {
        exercise(1L, DAY, 3700);
        SleepLog sleep = new SleepLog();
        sleep.setUserId(1L);
        sleep.setLogDate(DAY);
        sleep.setSleepMinutes(450);
        entityManager.persist(sleep);

        WeightLog weight = new WeightLog();
        weight.setUserId(1L);
        weight.setLogDate(DAY);
        weight.setWeightKg(new BigDecimal("58.25"));
        entityManager.persist(weight);

        Spo2Log spo2 = new Spo2Log();
        spo2.setUserId(1L);
        spo2.setLogDate(DAY);
        spo2.setSpo2(98);
        entityManager.persist(spo2);
        entityManager.flush();
        entityManager.clear();

        assertThat(snapshots.read(1L, DAY)).containsExactlyInAnyOrderEntriesOf(Map.of(
                "steps", 3700, "sleepMinutes", 450, "weightKg", new BigDecimal("58.25"), "spo2", 98));
        assertThat(snapshots.read(2L, DAY).values()).containsOnlyNulls();
        assertThat(snapshots.read(1L, DAY.plusDays(1)).values()).containsOnlyNulls();
    }

    private void exercise(Long userId, LocalDate date, int steps) {
        ExerciseLog log = new ExerciseLog();
        log.setUserId(userId);
        log.setLogDate(date);
        log.setSteps(steps);
        entityManager.persist(log);
    }
}
