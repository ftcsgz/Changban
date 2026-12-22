package com.changban.report.service;

import com.changban.common.security.JwtUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.health.entity.ExerciseLog;
import com.changban.health.entity.HealthRecord;
import com.changban.health.entity.WeightLog;
import com.changban.medication.entity.Reminder;
import com.changban.medication.entity.ReminderConfirmation;
import com.changban.medication.repository.ReminderConfirmationRepository;
import com.changban.notification.repository.InboxRepository;
import com.changban.report.repository.WeeklyReportRepository;
import com.changban.safety.entity.DailySafeLog;
import com.changban.safety.entity.HelpLog;
import com.changban.user.entity.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:h2:mem:weekly;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class WeeklyReportTest {
    private static final LocalDate START = LocalDate.of(2024, 12, 30);
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private EntityManager db;
    @Autowired private JwtUtil jwt;
    @Autowired private WeeklyReportJob job;
    @Autowired private WeeklyReportRepository issues;
    @Autowired private InboxRepository inbox;
    @Autowired private ReminderConfirmationRepository confirmations;
    private User elder;
    private User family;
    private FamilyBind binding;

    @BeforeEach
    void setup() {
        elder = user("weekly_01", "ROLE_ELDER");
        family = user("weekly_02", "ROLE_FAMILY");
        binding = new FamilyBind();
        binding.setFamilyId(family.getId());
        binding.setElderId(elder.getId());
        binding.setStatus("BOUND");
        binding.setInitiatorRole(family.getRole());
        binding.setCreateTime(START.minusMonths(1).atStartOfDay());
        db.persist(binding);
    }

    @Test
    void crossYearWeekSeparatesMissingAndZeroAndUsesOnlyCompatibleValues() throws Exception {
        checkin(START, "COMPLETED");
        checkin(START, "COMPLETED");
        checkin(START.plusDays(2), "MISSED");
        checkin(START.plusDays(6), "COMPLETED");
        checkin(START.plusWeeks(1), "COMPLETED");
        help(START.atStartOfDay(), "pending");
        help(START.plusDays(6).atTime(23, 59, 59), "DONE");
        help(START.plusWeeks(1).atStartOfDay(), "pending");
        bloodPressure(elder, START, 117);
        bloodPressure(elder, START, 121);
        bloodPressure(elder, START.minusDays(1), 150);
        bloodPressure(user("weekly_03", "ROLE_ELDER"), START, 130);
        glucose("6.35", "mmol/L");
        glucose("100.0", "mg/dL");
        steps(START, 0);
        steps(START.plusDays(6), 3210);
        var result = report(family, START);
        assertEquals(report(elder, START), result);
        assertEquals("2025-01-05", result.get("weekEnd").asText());
        assertEquals(2, result.get("checkinDays").asInt());
        assertEquals(2, result.get("helpCount").asInt());
        assertEquals(1, result.get("openHelpCount").asInt());
        assertEquals(1, result.get("excludedMeasurements").asInt());
        var pressure = metric(result, "systolic");
        assertEquals(1, pressure.get("days").asInt());
        assertEquals(2, pressure.get("count").asInt());
        assertEquals(117, pressure.get("minimum").asInt());
        assertEquals(121, pressure.get("maximum").asInt());
        assertEquals("mmHg", pressure.get("unit").asText());
        assertEquals(6.35, metric(result, "glucose").get("maximum").asDouble());
        assertEquals(1605, metric(result, "steps").get("average").asInt());
        assertTrue(metric(result, "sleepMinutes").get("average").isNull());
        assertFalse(report(elder, START.minusWeeks(2)).get("hasData").asBoolean());
    }

    @Test
    void previousWeekDefaultsAndAccessFollowTheCurrentBinding() throws Exception {
        var previous = WeeklyReportService.lastCompleteWeek(LocalDate.now(WeeklyReportService.ZONE));
        assertEquals(previous.toString(), report(family, null).get("weekStart").asText());
        assertTrue(report(elder, null).get("nextWeek").isNull());
        assertEquals(START, WeeklyReportService.lastCompleteWeek(START.plusDays(7)));
        assertEquals(START, WeeklyReportService.lastCompleteWeek(START.plusDays(13)));
        for (var invalid : new String[]{"wrong", START.plusDays(1).toString(), previous.plusWeeks(1).toString()}) {
            mvc.perform(get(path()).param("weekStart", invalid).header("Authorization", auth(elder)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get(path())).andExpect(status().isUnauthorized());
        binding.setStatus("UNBOUND");
        db.flush();
        mvc.perform(get(path()).header("Authorization", auth(family))).andExpect(status().isForbidden());
    }

    @Test
    void confirmationsAreRecordedOnceAndKeepTheirOriginalDetailsAcrossChanges() throws Exception {
        Reminder reminder = reminder();
        var url = "/api/health/reminders/" + reminder.getId();
        mvc.perform(post(url + "/taken").header("Authorization", auth(family))).andExpect(status().isOk());
        mvc.perform(post(url + "/taken").header("Authorization", auth(elder))).andExpect(status().isOk());
        mvc.perform(delete(url).header("Authorization", auth(elder))).andExpect(status().isOk());
        db.flush();
        db.clear();
        assertEquals(1, confirmations.count());
        var event = confirmations.findAll().get(0);
        assertEquals(family.getId(), event.getConfirmedBy());
        assertEquals(elder.getId(), event.getUserId());
        assertEquals(LocalDate.now(WeeklyReportService.ZONE), event.getConfirmedDate());
        assertEquals("示例甲", event.getMedicineName());
    }

    @Test
    void noHistoryIsInferredFromLegacyLastTakenDateAndDelegatedChecksAreCounted() throws Exception {
        Reminder reminder = reminder();
        reminder.setLastTakenDate(START);
        assertEquals(0, report(elder, START).get("confirmationCount").asInt());
        db.persist(new ReminderConfirmation(reminder, elder.getId(), START.atTime(8, 10)));
        db.persist(new ReminderConfirmation(reminder, family.getId(), START.plusDays(1).atTime(8, 20)));
        db.persist(new ReminderConfirmation(reminder, family.getId(), START.plusWeeks(1).atTime(8, 20)));
        reminder.setMedicineName("示例乙");
        var data = report(family, START);
        assertEquals(2, data.get("confirmationCount").asInt());
        assertEquals(1, data.get("familyConfirmationCount").asInt());
        assertEquals("示例甲", data.get("confirmations").get(0).get("medicineName").asText());
        assertTrue(data.get("confirmations").get(0).get("byFamily").asBoolean());
    }

    @Test
    void mondayIssueAndRestartSendOnceToBoundRecipientsAndReadReflectsLaterEntries() throws Exception {
        steps(START, 3000);
        LocalDate monday = START.plusWeeks(1);
        job.catchUp(monday.atTime(7, 59));
        assertEquals(0, issues.count());
        job.catchUp(monday.atTime(8, 0));
        assertEquals(1, issues.count());
        job.catchUp(monday.plusDays(4).atTime(10, 0));
        assertEquals(2, inbox.count());
        assertEquals(1, inbox.unreadCount(elder.getId()));
        assertEquals(1, inbox.unreadCount(family.getId()));
        assertTrue(inbox.findAll().stream().allMatch(item ->
                START.equals(item.getWeekStart()) && "weekly".equals(item.getCategory())));
        steps(START.plusDays(3), 1000);
        assertEquals(2000, metric(report(elder, START), "steps").get("average").asInt());
    }

    @Test
    void catchUpAfterOfflineMondaySkipsEmptyWeeksAndHandlesBackfill() {
        LocalDateTime wednesday = START.plusDays(9).atTime(12, 0);
        job.catchUp(wednesday);
        assertEquals(0, issues.count());
        assertEquals(0, inbox.count());
        steps(START, 0);
        job.catchUp(wednesday);
        assertEquals(1, issues.count());
        assertEquals(2, inbox.count());
    }

    @Test
    void trendsKeepMissingDatesAndDistinguishDailyMeansFromWeeklyTotalsAndChanges() throws Exception {
        bloodPressure(elder, START, 118);
        bloodPressure(elder, START, 122);
        bloodPressure(elder, START.plusDays(2), 119);
        glucose("6.30", "mmol/L");
        glucose("6.40", "mmol/L");
        glucose("99", "mg/dL");
        for (int rate : new int[]{70, 73}) {
            var row = new HealthRecord();
            row.setUserId(elder.getId());
            row.setRecordDate(START);
            row.setType("HEART_RATE");
            row.setUnit("bpm");
            row.setValue(BigDecimal.valueOf(rate));
            db.persist(row);
        }
        weight(START.plusDays(4), "62.15");
        assertTrue(metric(report(elder, START), "weight").get("change").isNull());
        weight(START.plusDays(1), "62.55");
        weight(START.plusDays(2), "61.00");
        steps(START, 1000);
        steps(START.plusDays(2), 2200);
        var result = report(family, START);
        var bp = metric(result, "systolic").get("trend");
        assertEquals(7, bp.size());
        assertEquals(120, bp.get(0).get("value").asInt());
        assertTrue(bp.get(1).get("value").isNull());
        assertEquals("2025-01-01", bp.get(2).get("date").asText());
        assertEquals(119, bp.get(2).get("value").asInt());
        assertEquals(6.35, metric(result, "glucose").get("trend").get(0).get("value").asDouble());
        assertEquals(71.5, metric(result, "heartRate").get("average").asDouble());
        assertEquals(3200, metric(result, "steps").get("total").asInt());
        assertEquals(-0.4, metric(result, "weight").get("change").asDouble());
    }

    private void weight(LocalDate date, String kg) {
        var row = new WeightLog();
        row.setUserId(elder.getId());
        row.setLogDate(date);
        row.setWeightKg(new BigDecimal(kg));
        db.persist(row);
    }

    private String path() {
        return "/api/health/weekly/" + elder.getId();
    }

    private String auth(User caller) {
        return "Bearer " + jwt.generateToken(caller.getId(), caller.getUsername(), caller.getRole());
    }

    private JsonNode report(User caller, LocalDate week) throws Exception {
        var request = get(path()).header("Authorization", auth(caller));
        if (week != null) request.param("weekStart", week.toString());
        return json.readTree(mvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }

    private JsonNode metric(JsonNode result, String key) {
        for (var metric : result.get("metrics")) {
            if (key.equals(metric.get("key").asText())) return metric;
        }
        throw new AssertionError("Missing metric " + key);
    }

    private User user(String name, String role) {
        User user = new User();
        user.setUsername(name);
        user.setName(name);
        user.setRole(role);
        user.setPassword("test-only");
        db.persist(user);
        return user;
    }

    private Reminder reminder() {
        Reminder r = new Reminder();
        r.setUserId(elder.getId());
        r.setMedicineName("示例甲");
        r.setReminderTime(LocalTime.of(8, 0));
        db.persist(r);
        return r;
    }

    private void steps(LocalDate date, int value) {
        var row = new ExerciseLog();
        row.setUserId(elder.getId());
        row.setLogDate(date);
        row.setSteps(value);
        db.persist(row);
    }

    private void checkin(LocalDate date, String status) {
        var row = new DailySafeLog();
        row.setUserId(elder.getId());
        row.setLogDate(date);
        row.setStatus(status);
        db.persist(row);
    }

    private void help(LocalDateTime date, String status) {
        var row = new HelpLog();
        row.setUserId(elder.getId());
        row.setCreateTime(date);
        row.setStatus(status);
        db.persist(row);
    }

    private void bloodPressure(User who, LocalDate date, int systolic) {
        var row = new HealthRecord();
        row.setUserId(who.getId());
        row.setRecordDate(date);
        row.setSystolic(systolic);
        row.setDiastolic(75);
        row.setUnit("mmHg");
        row.setType("BP");
        db.persist(row);
    }

    private void glucose(String value, String unit) {
        var row = new HealthRecord();
        row.setUserId(elder.getId());
        row.setRecordDate(START);
        row.setValue(new BigDecimal(value));
        row.setUnit(unit);
        row.setType("GLUCOSE");
        db.persist(row);
    }
}
