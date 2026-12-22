package com.changban.common.security;

import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.medication.repository.ReminderRepository;
import com.changban.safety.repository.EmergencyContactRepository;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Exercises real JWT authentication, SecurityFilterChain and ownership checks on an isolated database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.config.import=optional:classpath:/community-cleanup-no-local.properties",
        "spring.datasource.url=jdbc:h2:mem:community_authorization;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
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
class RetiredCommunityAuthorizationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private FamilyBindRepository familyBindRepository;
    @Autowired private RequestMappingHandlerMapping requestMappingHandlerMapping;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;
    @Autowired private ReminderRepository reminderRepository;
    @Autowired private EmergencyContactRepository emergencyContactRepository;

    private User elder;
    private User family;
    private User unrelatedElder;
    private User retiredAdmin;

    @BeforeEach
    void createIsolatedAccounts() {
        elder = createUser("cleanup-elder", "ROLE_ELDER");
        family = createUser("cleanup-family", "ROLE_FAMILY");
        unrelatedElder = createUser("cleanup-other-elder", "ROLE_ELDER");
        retiredAdmin = createUser("cleanup-retired-admin", "ROLE_ADMIN");

        FamilyBind bind = new FamilyBind();
        bind.setElderId(elder.getId());
        bind.setFamilyId(family.getId());
        bind.setStatus("BOUND");
        bind.setInitiatorRole("ROLE_FAMILY");
        bind.setCreateTime(LocalDateTime.now());
        familyBindRepository.saveAndFlush(bind);
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/health/records/%d?type=BP, ROLE_ELDER",
            "GET, /api/schedules/today/%d, ROLE_ELDER",
            "GET, /api/important-dates/%d, ROLE_ELDER",
            "GET, /api/help/logs/%d, ROLE_ELDER",
            "GET, /api/family/elders, ROLE_FAMILY",
            "GET, /api/family/pending-help, ROLE_FAMILY",
            "GET, /api/safe/today-status, ROLE_ELDER",
            "POST, /api/user/heartbeat, ROLE_ELDER"
    })
    void retainedRolesCanStillUseBusinessEndpoints(String method, String path, String role) throws Exception {
        User caller = "ROLE_ELDER".equals(role) ? elder : family;
        mockMvc.perform(businessRequest(method, path).header("Authorization", bearer(caller)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/health/records/%d?type=BP",
            "GET, /api/schedules/today/%d",
            "GET, /api/important-dates/%d",
            "GET, /api/help/logs/%d",
            "GET, /api/family/elders",
            "GET, /api/family/pending-help",
            "GET, /api/safe/today-status",
            "POST, /api/user/heartbeat"
    })
    void retiredAdminIsForbiddenAtEveryFormerlyAllowedBusinessGroup(String method, String path) throws Exception {
        mockMvc.perform(businessRequest(method, path).header("Authorization", bearer(retiredAdmin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void anonymousAndInvalidTokensCannotAccessBusinessData() throws Exception {
        mockMvc.perform(get("/ws/xunfei-iat")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/family/elders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/family/elders").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_ELDER", "ROLE_FAMILY"})
    void retainedRolesCanLogInThroughTheRealAuthenticationChain(String role) throws Exception {
        User caller = "ROLE_ELDER".equals(role) ? elder : family;
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + caller.getUsername() + "\",\"password\":\"test-only-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void boundFamilyCanReadHealthAndHelpLogs() throws Exception {
        mockMvc.perform(get("/api/health/records/{id}", elder.getId()).param("type", "BP")
                        .header("Authorization", bearer(family)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/help/logs/{id}", elder.getId()).header("Authorization", bearer(family)))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_ELDER", "ROLE_FAMILY"})
    void anotherEldersHelpRequiresOwnershipOrBinding(String role) throws Exception {
        User caller = "ROLE_ELDER".equals(role) ? elder : family;
        mockMvc.perform(get("/api/help/logs/{id}", unrelatedElder.getId())
                        .header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden());
    }

    @Test
    void emergencyContactsRemainElderOnly() throws Exception {
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", bearer(elder)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", bearer(family)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", bearer(retiredAdmin)))
                .andExpect(status().isForbidden());
    }

    @Test
    void publicHealthRemainsPublic() throws Exception {
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void retiredControllerGroupsHaveNoRegisteredHandlers() {
        var paths = requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(mapping -> mapping.getPatternValues().stream()).toList();
        assertThat(paths).contains("/api/help/log", "/api/safe/checkin",
                "/api/family/bind/request-by-family", "/api/family/events");
        for (String root : List.of("/api/notices", "/api/community", "/api/mutual-aid",
                "/api/assist", "/api/xunfei", "/api/health/medicine-stock", "/api/health/visits",
                "/api/health/vaccinations", "/api/health/water", "/api/health/diet", "/api/health/mood")) {
            assertThat(paths).as("Retired controller group %s", root)
                    .noneMatch(path -> path.equals(root) || path.startsWith(root + "/"));
        }
    }

    @Test
    void contactsPersistAcrossQueriesAndFreshLoginAndAreDeleted() throws Exception {
        long id = createContact(elder);
        entityManager.flush();
        entityManager.clear();
        var login = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"cleanup-elder\",\"password\":\"test-only-password\"}"))
                .andExpect(status().isOk()).andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].elderUserId").value(elder.getId()));
        mockMvc.perform(delete("/api/emergency-contacts/{id}", id).header("Authorization", bearer(elder)))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", bearer(elder)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        assertFalse(emergencyContactRepository.existsById(id));
    }

    @Test
    void anotherElderCannotReadUpdateOrDeleteContacts() throws Exception {
        long id = createContact(elder);
        mockMvc.perform(get("/api/emergency-contacts").param("elderUserId", elder.getId().toString())
                        .header("Authorization", bearer(unrelatedElder)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(delete("/api/emergency-contacts/{id}", id).header("Authorization", bearer(unrelatedElder)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/emergency-contacts/{id}", id).header("Authorization", bearer(unrelatedElder))
                        .contentType(MediaType.APPLICATION_JSON).content(contactJson()))
                .andExpect(status().isForbidden());
        assertEquals(elder.getId(), emergencyContactRepository.findById(id).orElseThrow().getElderUserId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_FAMILY", "ROLE_ADMIN"})
    void contactsRejectOtherRolesForAllOperations(String role) throws Exception {
        User caller = role.equals("ROLE_FAMILY") ? family : retiredAdmin;
        long id = createContact(elder);
        mockMvc.perform(get("/api/emergency-contacts").header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/emergency-contacts").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON).content(contactJson()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/emergency-contacts/{id}", id).header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden());
    }

    @Test
    void contactsRequireValidAuthentication() throws Exception {
        mockMvc.perform(get("/api/emergency-contacts")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/emergency-contacts").header("Authorization", "Bearer invalid")
                        .contentType(MediaType.APPLICATION_JSON).content(contactJson()))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"displayName\":\"\",\"phone\":\"10000000001\",\"priorityOrder\":1}",
            "{\"displayName\":\"Test\",\"phone\":\"123\",\"priorityOrder\":1}",
            "{\"displayName\":\"Test\",\"phone\":\"10000000001\",\"priorityOrder\":21}"
    })
    void invalidContactsAreNotSaved(String payload) throws Exception {
        mockMvc.perform(post("/api/emergency-contacts").header("Authorization", bearer(elder))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());
        assertEquals(0, emergencyContactRepository.countByElderUserId(elder.getId()));
    }

    @Test
    void missingContactRetainsExistingForbiddenContract() throws Exception {
        mockMvc.perform(delete("/api/emergency-contacts/{id}", Long.MAX_VALUE)
                        .header("Authorization", bearer(elder)))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_ELDER", "ROLE_FAMILY"})
    void reminderCreateTakeAndDeletePersistForAuthorizedRoles(String role) throws Exception {
        User caller = role.equals("ROLE_ELDER") ? elder : family;
        long id = createReminder(caller, elder.getId());
        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get("/api/health/reminders/{id}", elder.getId()).header("Authorization", bearer(caller)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mockMvc.perform(post("/api/health/reminders").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":" + id + ",\"userId\":" + elder.getId()
                                + ",\"medicineName\":\"Edited test medicine\",\"reminderTime\":\"08:30\",\"dosage\":\"2\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.medicineName").value("Edited test medicine"));
        mockMvc.perform(post("/api/health/reminders/{id}/taken", id).header("Authorization", bearer(caller)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lastTakenDate").isNotEmpty());
        mockMvc.perform(delete("/api/health/reminders/{id}", id).header("Authorization", bearer(caller)))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get("/api/health/reminders/{id}", elder.getId()).header("Authorization", bearer(caller)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        assertFalse(reminderRepository.existsById(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NONE", "PENDING", "REJECTED", "UNBOUND"})
    void familyWithoutConfirmedBindingCannotOperateReminders(String relationStatus) throws Exception {
        long id = createReminder(unrelatedElder, unrelatedElder.getId());
        if (!"NONE".equals(relationStatus)) {
            FamilyBind relation = new FamilyBind();
            relation.setFamilyId(family.getId());
            relation.setElderId(unrelatedElder.getId());
            relation.setStatus(relationStatus);
            relation.setInitiatorRole("ROLE_FAMILY");
            relation.setCreateTime(LocalDateTime.now());
            familyBindRepository.saveAndFlush(relation);
        }
        assertReminderAccessDenied(family, unrelatedElder.getId(), id);
    }

    @Test
    void elderCannotOperateAnotherEldersReminders() throws Exception {
        long id = createReminder(unrelatedElder, unrelatedElder.getId());
        assertReminderAccessDenied(elder, unrelatedElder.getId(), id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ROLE_ELDER", "ROLE_FAMILY"})
    void callerCannotOverwriteForeignReminderBySupplyingAuthorizedUserId(String role) throws Exception {
        User caller = role.equals("ROLE_ELDER") ? elder : family;
        long id = createReminder(unrelatedElder, unrelatedElder.getId());
        mockMvc.perform(post("/api/health/reminders").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":" + id + ",\"userId\":" + elder.getId()
                                + ",\"medicineName\":\"Overwrite attempt\",\"reminderTime\":\"09:00\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        entityManager.flush();
        entityManager.clear();
        var unchanged = reminderRepository.findById(id).orElseThrow();
        assertEquals(unrelatedElder.getId(), unchanged.getUserId());
        assertEquals("Test medicine", unchanged.getMedicineName());
        assertEquals(java.time.LocalTime.of(8, 0), unchanged.getReminderTime());
        assertEquals("1", unchanged.getDosage());
    }

    @Test
    void missingReminderRetainsExistingBadRequestContract() throws Exception {
        mockMvc.perform(delete("/api/health/reminders/{id}", Long.MAX_VALUE).header("Authorization", bearer(elder)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reminderEndpointsStillRequireValidAuthentication() throws Exception {
        mockMvc.perform(get("/api/health/reminders/{id}", elder.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/health/reminders").header("Authorization", "Bearer invalid-token")
                        .contentType(MediaType.APPLICATION_JSON).content(reminderJson(elder.getId())))
                .andExpect(status().isUnauthorized());
        assertEquals(0, reminderRepository.findByUserId(elder.getId()).size());
    }

    private void assertReminderAccessDenied(User caller, Long ownerId, long reminderId) throws Exception {
        mockMvc.perform(get("/api/health/reminders/{id}", ownerId).header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(post("/api/health/reminders").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON).content(reminderJson(ownerId)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/health/reminders/{id}/taken", reminderId).header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/health/reminders/{id}", reminderId).header("Authorization", bearer(caller)))
                .andExpect(status().isForbidden());
        assertEquals(ownerId, reminderRepository.findById(reminderId).orElseThrow().getUserId());
    }

    private String contactJson() {
        return "{\"displayName\":\"Test contact\",\"phone\":\"10000000001\",\"priorityOrder\":1,"
                + "\"contactType\":\"FAMILY\",\"elderUserId\":" + unrelatedElder.getId() + "}";
    }

    private long createContact(User caller) throws Exception {
        var result = mockMvc.perform(post("/api/emergency-contacts").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON).content(contactJson()))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String reminderJson(Long ownerId) {
        return "{\"userId\":" + ownerId + ",\"medicineName\":\"Test medicine\",\"reminderTime\":\"08:00\",\"dosage\":\"1\"}";
    }

    private long createReminder(User caller, Long ownerId) throws Exception {
        var result = mockMvc.perform(post("/api/health/reminders").header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON).content(reminderJson(ownerId)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private User createUser(String username, String role) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("test-only-password"));
        user.setName(username);
        user.setRole(role);
        return userRepository.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
    }

    private MockHttpServletRequestBuilder businessRequest(String method, String path) {
        return request(HttpMethod.valueOf(method), String.format(path, elder.getId()));
    }

}
