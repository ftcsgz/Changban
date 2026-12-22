package com.changban.family;

import com.changban.common.security.JwtUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.health.repository.HealthRecordRepository;
import com.changban.medication.entity.Reminder;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.web.resources.static-locations=classpath:/static/",
        "spring.config.import=optional:classpath:/family-care-test-only.properties",
        "spring.datasource.url=jdbc:h2:mem:family_care;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.seed-demo-data=false"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = true, print = MockMvcPrint.NONE)
@Transactional
class FamilyCareFlowTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwt;
    @Autowired private UserRepository users;
    @Autowired private FamilyBindRepository bindings;
    @Autowired private HealthRecordRepository measurements;
    @Autowired private EntityManager entityManager;

    private User elder;
    private User family;
    private User other;

    @BeforeEach
    void accounts() {
        elder = account("elder", "ROLE_ELDER", "10000000001");
        family = account("family", "ROLE_FAMILY", "10000000002");
        other = account("other", "ROLE_ELDER", "10000000003");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void invitationsRequireConsentInEitherDirectionAndAllowRetryAfterRejection(boolean sentByElder) throws Exception {
        User sender = sentByElder ? elder : family;
        User recipient = sentByElder ? family : elder;
        User outsider = sentByElder ? account("sibling", "ROLE_FAMILY", "10000000004") : other;
        String base = "/api/family/bind/";
        String incoming = base + (sentByElder ? "pending-for-family" : "pending-for-elder");
        String prefix = sentByElder ? "elder" : "family";
        String summary = "/api/family/insight/elder/" + elder.getId();

        invite(sender, recipient);
        rejected(family, post(base + "request-by-family"), Map.of("elderPhone", elder.getPhone()), 400);
        rejected(elder, post(base + "request-by-elder"), Map.of("familyPhone", family.getPhone()), 400);
        JsonNode requests = call(recipient, get(incoming));
        assertEquals(1, requests.size());
        JsonNode invitation = requests.get(0);
        long id = invitation.get("id").asLong();
        assertEquals(sender.getName(), invitation.get(prefix + "Name").asText());
        assertEquals("*******" + sender.getPhone().substring(7), invitation.get(prefix + "PhoneMasked").asText());
        assertFalse(invitation.toString().contains(sender.getPhone()));
        assertEquals(0, call(outsider, get(incoming)).size());
        assertEquals(id, call(sender, get(base + "outgoing")).get(0).get("id").asLong());
        rejected(sender, post(base + "handle/" + id), Map.of("action", "accept"), 403);
        rejected(outsider, post(base + "handle/" + id), Map.of("action", "reject"), 403);
        rejected(family, get(summary), null, 403);

        call(recipient, post(base + "handle/" + id), Map.of("action", "reject"));
        assertEquals(0, call(recipient, get(incoming)).size());
        assertEquals(0, call(sender, get(base + "outgoing")).size());
        rejected(recipient, post(base + "handle/" + id), Map.of("action", "accept"), 403);
        rejected(family, get(summary), null, 403);

        invite(sender, recipient);
        long retry = call(recipient, get(incoming)).get(0).get("id").asLong();
        call(recipient, post(base + "handle/" + retry), Map.of("action", "accept"));
        assertEquals(0, call(recipient, get(incoming)).size());
        assertEquals(0, call(sender, get(base + "outgoing")).size());
        assertEquals(family.getId().longValue(), call(elder, get("/api/family/my-family")).get(0).get("id").asLong());
        assertEquals(elder.getId().longValue(), call(family, get("/api/family/elders")).get(0).get("id").asLong());
        call(family, get(summary));
        rejected(sender, delete(base + "request/" + retry), null, 400);
        rejected(family, post(base + "request-by-family"), Map.of("elderPhone", elder.getPhone()), 400);
        rejected(elder, post(base + "request-by-elder"), Map.of("familyPhone", family.getPhone()), 400);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void onlySenderCanWithdrawAndWithdrawnRequestsCannotBeAccepted(boolean sentByElder) throws Exception {
        User sender = sentByElder ? elder : family;
        User recipient = sentByElder ? family : elder;
        invite(sender, recipient);
        JsonNode request = call(sender, get("/api/family/bind/outgoing")).get(0);
        long id = request.path("id").asLong();
        assertEquals(recipient.getId().longValue(), request.path("targetId").asLong());
        assertEquals(recipient.getName(), request.path("targetName").asText());
        assertEquals(0, call(recipient, get("/api/family/bind/outgoing")).size());
        rejected(recipient, delete("/api/family/bind/request/" + id), null, 403);
        call(sender, delete("/api/family/bind/request/" + id));
        assertEquals(0, call(sender, get("/api/family/bind/outgoing")).size());
        rejected(recipient, post("/api/family/bind/handle/" + id), Map.of("action", "accept"), 403);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void eitherMemberCanUnbindAndAccessStopsEvenWithHistoricDuplicates(boolean byElder) throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        relationship(elder, "BOUND", "ROLE_ELDER");
        relationship(other, "BOUND", "ROLE_ELDER");
        String summary = "/api/family/insight/elder/" + elder.getId();
        call(family, get(summary));
        call(byElder ? elder : family, delete("/api/family/bind/member/" +
                (byElder ? family.getId() : elder.getId())));
        entityManager.flush();
        entityManager.clear();
        rejected(family, get(summary), null, 403);
        rejected(family, get("/api/health/sleep/" + elder.getId()), null, 403);
        rejected(family, get("/api/family/messages/" + elder.getId()), null, 403);
        rejected(family, get("/api/schedules/today/" + elder.getId()), null, 403);
        rejected(family, post("/api/health/records"), bp(elder, 121), 403);
        assertEquals(other.getId().longValue(), call(family, get("/api/family/elders")).get(0).path("id").asLong());
        call(elder, get(summary));
    }

    @Test
    void legacyUndirectedInvitationCanBeReplacedButNeverApproved() throws Exception {
        FamilyBind legacy = relationship(elder, "PENDING", null);
        rejected(elder, post("/api/family/bind/handle/" + legacy.getId()), Map.of("action", "accept"), 400);
        call(family, post("/api/family/bind/request"), Map.of("elderPhone", elder.getPhone()));
        assertEquals("EXPIRED", legacy.getStatus());
        JsonNode pending = call(elder, get("/api/family/bind/pending-for-elder")).get(0);
        assertEquals("*******0002", pending.path("familyPhoneMasked").asText());
        long directed = pending.path("id").asLong();
        call(elder, post("/api/family/bind/handle/" + directed), Map.of("action", "accept"));
        JsonNode member = call(family, get("/api/family/elders")).get(0);
        assertEquals(elder.getPhone(), member.path("phone").asText());
        assertFalse(member.has("username"));
        assertFalse(member.has("password"));
        rejected(elder, get("/api/family/elders"), null, 403);
    }

    @Test
    void checkinIsRecordedOnceAndPendingHelpTakesPriorityWithoutHeartbeat() throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        rejected(family, post("/api/safe/checkin"), null, 403);
        JsonNode help = call(elder, post("/api/help/log"));
        String summary = "/api/family/insight/elder/" + elder.getId();
        JsonNode attention = call(family, get(summary));
        assertEquals(1, attention.path("pendingHelpCount").asInt());
        assertEquals("有 1 条站内求助待处理", attention.path("attentionReasons").get(0).asText());
        String helpPath = "/api/help/log/" + help.path("id").asLong();
        JsonNode notification = call(elder, get(helpPath + "/notifications")).get(0);
        assertEquals("SIMULATED_SENT", notification.path("status").asText());
        assertTrue(notification.path("targetPhone").isNull());
        assertEquals("已记录今日平安，已绑定的家人可在站内查看",
                call(elder, post("/api/safe/checkin")).path("message").asText());
        call(elder, post("/api/safe/checkin"));
        assertEquals(1, call(elder, get("/api/safe/history?days=1")).size());
        rejected(elder, get("/api/safe/history?days=0"), null, 400);
        call(family, put(helpPath + "/status"), Map.of("status", "DONE"));
        JsonNode after = call(family, get(summary));
        assertEquals(0, after.path("pendingHelpCount").asInt());
        assertTrue(after.path("checkedInToday").asBoolean());
        assertFalse(after.path("checkinTime").asText().isBlank());
        assertTrue(after.path("needsAttention").isBoolean());
        assertFalse(after.path("needsAttention").asBoolean());
    }

    @Test
    void sameDayRecordsAreChronologicalAndOnlyNewMeasurementsCanBeSubmitted() throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        JsonNode first = call(elder, post("/api/health/records"), bp(elder, 120));
        call(elder, post("/api/health/records"), bp(elder, 128));
        rejected(elder, post("/api/health/records"),
                Map.of("id", first.path("id").asLong(), "type", "BP", "systolic", 100, "diastolic", 70), 400);
        rejected(other, post("/api/health/records"), bp(elder, 111), 403);
        rejected(elder, post("/api/health/records"), Map.of("type", "GLUCOSE", "value", 8, "unit", "bpm"), 400);
        rejected(elder, post("/api/health/records"), Map.of("type", "BP", "systolic", 111), 400);
        rejected(elder, post("/api/health/records"),
                Map.of("type", "HEART_RATE", "value", 80, "recordDate", LocalDate.now().plusDays(2)), 400);
        assertEquals(2, measurements.count());
        JsonNode trend = call(family, get("/api/health/records/" + elder.getId() + "?type=BP"));
        assertEquals(120, trend.get(0).path("systolic").asInt());
        assertEquals(128, trend.get(1).path("systolic").asInt());
        JsonNode summary = call(family, get("/api/family/insight/elder/" + elder.getId()));
        assertEquals(128, summary.path("latestBp").path("systolic").asInt());
        assertEquals(128, summary.path("latestHealth").path("systolic").asInt());
    }

    @Test
    void editingReminderKeepsServerOwnedConfirmationAndCannotMoveItBetweenParents() throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        relationship(other, "BOUND", "ROLE_FAMILY");
        String url = "/api/health/reminders";
        rejected(elder, post(url), Map.of("userId", elder.getId(), "medicineName", "  "), 400);
        long id = call(family, post(url), Map.of("userId", elder.getId(), "medicineName", "A",
                "reminderTime", "15:00")).path("id").asLong();
        call(elder, post(url), Map.of("userId", elder.getId(), "medicineName", "B", "reminderTime", "08:00"));
        JsonNode taken = call(elder, post(url + "/" + id + "/taken"));
        call(family, post(url), Map.of("id", id, "userId", elder.getId(), "medicineName", "A",
                "reminderTime", "19:00", "dosage", "", "lastTakenDate", "2001-01-01"));
        rejected(family, post(url), Map.of("id", id, "userId", other.getId(), "medicineName", "A2",
                "reminderTime", "19:00"), 403);
        entityManager.flush();
        entityManager.clear();
        JsonNode reminders = call(elder, get(url + "/" + elder.getId()));
        assertEquals("B", reminders.get(0).path("medicineName").asText());
        assertEquals("A", reminders.get(1).path("medicineName").asText());
        assertEquals("19:00:00", reminders.get(1).path("reminderTime").asText());
        assertTrue(reminders.get(1).path("dosage").isNull());
        assertEquals(taken.path("lastTakenDate"), reminders.get(1).path("lastTakenDate"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void sameDayConfirmationPreventsEitherEditorFromRewritingMedication(boolean editByElder) throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        User editor = editByElder ? elder : family;
        User confirmer = editByElder ? family : elder;
        String url = "/api/health/reminders";
        long id = call(editor, post(url), Map.of("userId", elder.getId(), "medicineName", "A",
                "dosage", "原剂量", "reminderTime", "08:00")).path("id").asLong();
        JsonNode taken = call(confirmer, post(url + "/" + id + "/taken"));
        mvc.perform(authorized(editor, post(url), Map.of("id", id, "userId", elder.getId(),
                        "medicineName", "B", "reminderTime", "10:00", "lastTakenDate", "2001-01-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("今天已确认服药，只能修改提醒时间，不能更改药名或剂量"));
        for (String invalid : new String[]{"改动剂量", ""}) {
            rejected(editor, post(url), Map.of("id", id, "userId", elder.getId(),
                    "medicineName", "A", "dosage", invalid, "reminderTime", "10:00"), 400);
        }
        entityManager.flush();
        entityManager.clear();
        assertEquals(taken, call(confirmer, get(url + "/" + elder.getId())).get(0));
        JsonNode updated = call(editor, post(url), Map.of("id", id, "userId", elder.getId(),
                "medicineName", " A ", "reminderTime", "09:00"));
        assertEquals("09:00:00", updated.path("reminderTime").asText());
        assertEquals("原剂量", updated.path("dosage").asText());
        assertEquals(taken.path("lastTakenDate"), updated.path("lastTakenDate"));
    }

    @Test
    void oldEditFormCannotOverwriteAnotherDevicesUpdate() throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        String url = "/api/health/reminders";
        var original = Map.of("medicineName", "A", "reminderTime", "08:00", "dosage", "");
        long id = call(elder, post(url), Map.of("userId", elder.getId(), "medicineName", "A",
                "reminderTime", "08:00")).get("id").asLong();
        JsonNode saved = call(family, post(url), Map.of("userId", elder.getId(), "id", id,
                "medicineName", "A", "reminderTime", "09:00", "expected", original));
        mvc.perform(authorized(elder, post(url), Map.of("userId", elder.getId(), "id", id, "medicineName", "A",
                        "reminderTime", "10:00", "expected", original)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("提醒已在其他设备更新，请重新核对"));
        entityManager.flush();
        entityManager.clear();
        assertEquals(saved, call(elder, get(url + "/" + elder.getId())).get(0));
    }

    @Test
    void previousDayConfirmationDoesNotLockTodaysMedication() throws Exception {
        String url = "/api/health/reminders";
        long id = call(elder, post(url), Map.of("userId", elder.getId(), "medicineName", "A",
                "dosage", "原剂量", "reminderTime", "08:00")).path("id").asLong();
        LocalDate yesterday = LocalDate.now().minusDays(1);
        entityManager.find(Reminder.class, id).setLastTakenDate(yesterday);
        entityManager.flush();
        entityManager.clear();
        JsonNode changed = call(elder, post(url), Map.of("id", id, "userId", elder.getId(),
                "medicineName", "B", "dosage", "新剂量", "reminderTime", "09:00"));
        assertEquals("B", changed.path("medicineName").asText());
        assertEquals("新剂量", changed.path("dosage").asText());
        assertEquals(yesterday.toString(), changed.path("lastTakenDate").asText());
    }

    @ParameterizedTest
    @CsvSource({"B,原剂量,08:00", "A,新剂量,08:00", "A,原剂量,09:00"})
    void aStaleConfirmationCannotMarkAnEditedReminderAsTaken(String name, String dosage, String time) throws Exception {
        relationship(elder, "BOUND", "ROLE_FAMILY");
        String url = "/api/health/reminders";
        var displayed = Map.of("userId", elder.getId(), "medicineName", "A",
                "dosage", "原剂量", "reminderTime", "08:00");
        long id = call(elder, post(url), displayed).path("id").asLong();
        var changed = Map.of("userId", elder.getId(), "id", id, "medicineName", name,
                "dosage", dosage, "reminderTime", time);
        call(family, post(url), changed);
        String confirm = url + "/" + id + "/taken";
        mvc.perform(authorized(elder, post(confirm), displayed))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("用药提醒已变更，请刷新后核对药名、剂量和时间再确认"));
        entityManager.flush();
        entityManager.clear();
        assertTrue(call(elder, get(url + "/" + elder.getId())).get(0).path("lastTakenDate").isNull());
        assertEquals(LocalDate.now().toString(), call(elder, post(confirm), changed).path("lastTakenDate").asText());
    }

    @Test
    void scheduleUpdateValidatesTitleAndRepeatedCompletionPreservesTime() throws Exception {
        JsonNode task = call(elder, post("/api/schedules"), Map.of("userId", elder.getId(), "title", "买菜"));
        String url = "/api/schedules/" + task.path("id").asLong();
        rejected(other, put(url + "/complete"), null, 403);
        rejected(elder, put(url), Map.of("title", "   "), 400);
        rejected(elder, put(url), Map.of("title", "x".repeat(201)), 400);
        call(elder, put(url), Map.of("title", "买菜和水果"));
        JsonNode first = call(elder, put(url + "/complete"));
        assertEquals("买菜和水果", first.path("title").asText());
        assertEquals(first.path("completedAt"), call(elder, put(url + "/complete")).path("completedAt"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/login", "/elder/health", "/family/care"})
    void clientRoutesForwardToIndexWithoutRequiringApiCredentials(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void unknownAssetsAndProtectedApiCallsDoNotReturnTheClientPage() throws Exception {
        mvc.perform(get("/assets/does-not-exist-for-tests.js")).andExpect(status().isNotFound());
        mvc.perform(get("/api/family/elders")).andExpect(status().isUnauthorized());
    }

    private Map<String, Object> bp(User user, int systolic) {
        return Map.of("userId", user.getId(), "type", "BP", "systolic", systolic, "diastolic", 75);
    }

    private void invite(User sender, User recipient) throws Exception {
        boolean sentByElder = "ROLE_ELDER".equals(sender.getRole());
        String endpoint = sentByElder ? "request-by-elder" : "request-by-family";
        String phoneKey = sentByElder ? "familyPhone" : "elderPhone";
        call(sender, post("/api/family/bind/" + endpoint), Map.of(phoneKey, recipient.getPhone()));
    }

    private User account(String name, String role, String phone) {
        User user = new User();
        user.setName(name);
        user.setUsername(name);
        user.setPassword("not-used-in-token-tests");
        user.setPhone(phone);
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private FamilyBind relationship(User parent, String state, String initiator) {
        FamilyBind bind = new FamilyBind();
        bind.setFamilyId(family.getId());
        bind.setElderId(parent.getId());
        bind.setStatus(state);
        bind.setCreateTime(LocalDateTime.now());
        bind.setInitiatorRole(initiator);
        return bindings.saveAndFlush(bind);
    }

    private JsonNode call(User caller, MockHttpServletRequestBuilder request) throws Exception {
        return call(caller, request, null);
    }

    private JsonNode call(User caller, MockHttpServletRequestBuilder request, Object payload) throws Exception {
        return json.readTree(mvc.perform(authorized(caller, request, payload))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private void rejected(User caller, MockHttpServletRequestBuilder request, Object payload, int expected)
            throws Exception {
        mvc.perform(authorized(caller, request, payload)).andExpect(status().is(expected));
    }

    private MockHttpServletRequestBuilder authorized(User caller, MockHttpServletRequestBuilder request, Object payload)
            throws Exception {
        String token = jwt.generateToken(caller.getId(), caller.getUsername(), caller.getRole());
        if (payload != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(payload));
        }
        return request.header("Authorization", "Bearer " + token);
    }
}
