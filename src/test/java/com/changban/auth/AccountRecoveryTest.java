package com.changban.auth;

import com.changban.auth.entity.AccountRecovery;
import com.changban.auth.repository.AccountRecoveryRepository;
import com.changban.auth.service.RecoveryMail;
import com.changban.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:h2:mem:recovery_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
@RecordApplicationEvents
class AccountRecoveryTest {
    private static final String PUBLIC = "/api/auth/recovery/";
    private static final String SECURITY = "/api/user/security";
    private static final String PASSWORD = "OldPass123";
    private static final AtomicInteger USERS = new AtomicInteger();
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired AccountRecoveryRepository credentials;
    @MockitoBean RecoveryMail mail;
    @Autowired ApplicationEvents events;

    private record Account(String username, String token, Long userId) {}
    private Account create() throws Exception {
        int n = USERS.incrementAndGet();
        String name = "recover" + n;
        send("/api/auth/register", null, Map.of("username", name, "name", "测试", "phone",
                "11111111%03d".formatted(n), "role", "ROLE_ELDER", "password", PASSWORD), 200);
        JsonNode body = send("/api/auth/login", null, Map.of("username", name, "password", PASSWORD), 200);
        return new Account(name, body.path("token").asText(), body.path("id").asLong());
    }

    private JsonNode send(String endpoint, String token, Object body, int expected) throws Exception {
        var request = post(endpoint).contentType(APPLICATION_JSON).content(json.writeValueAsBytes(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        var result = mvc.perform(request).andExpect(status().is(expected)).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private String issue(Account account) throws Exception {
        return send(SECURITY + "/backup", account.token(), Map.of("password", PASSWORD), 200).path("code").asText();
    }

    @Test
    void resetConsumesProofAndRevokesSessionAndBackup() throws Exception {
        Account actor = create();
        String backup = issue(actor);
        assertTrue(backup.matches("[A-Z2-9]{4}(-[A-Z2-9]{4}){6}"));
        assertTrue(credentials.findAll().stream().noneMatch(a -> a.getProof().contains(backup)));
        JsonNode verified = send(PUBLIC + "verify", null, Map.of("backup", backup), 200);
        assertEquals(actor.username(), verified.path("username").asText());
        send(PUBLIC + "verify", null, Map.of("backup", backup), 400);
        String replacement = issue(actor);
        String ticket = verified.path("ticket").asText();
        send(PUBLIC + "reset", null, Map.of("ticket",ticket,"newPassword",PASSWORD), 400);
        Map<String, String> reset = Map.of("ticket", ticket, "newPassword", "UpdatedPassword9");
        send(PUBLIC + "reset", null, reset, 200);
        send(PUBLIC + "reset", null, reset, 400);
        send(PUBLIC + "verify", null, Map.of("backup", replacement), 400);
        mvc.perform(get(SECURITY).header("Authorization", "Bearer " + actor.token())).andExpect(status().isUnauthorized());
        send("/api/auth/login", null, Map.of("username", actor.username(), "password", PASSWORD), 400);
        JsonNode login = send("/api/auth/login", null, Map.of("username", actor.username(), "password", "UpdatedPassword9"), 200);
        mvc.perform(get(SECURITY).header("Authorization", "Bearer " + login.path("token").asText())).andExpect(status().isOk());
    }

    @Test
    void oldAndExpiredBackupRejectedAndRequiresCurrentPassword() throws Exception {
        Account actor = create();
        send(SECURITY + "/backup", null, Map.of("password", PASSWORD), 401);
        send(SECURITY + "/backup", actor.token(), Map.of("password", "wrong"), 400);
        String first = issue(actor);
        String next = issue(actor);
        send(PUBLIC + "verify", null, Map.of("backup", first), 400);
        var entry = credentials.findAll().stream().filter(c -> actor.userId().equals(c.getUserId())
                && c.getPurpose().equals("BACKUP")).findFirst().orElseThrow();
        credentials.saveAndFlush(new AccountRecovery(entry.getSlot(), entry.getUserId(), "BACKUP",
                entry.getProof(), LocalDateTime.now().minusHours(1)));
        send(PUBLIC + "verify", null, Map.of("backup", next), 400);
    }

    @Test
    void onlyOneConcurrentRedemptionCanSucceed() throws Exception {
        String backup = issue(create());
        java.util.function.Supplier<Integer> attempt = () -> {
            try {
                return mvc.perform(post(PUBLIC + "verify").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("backup", backup)))).andReturn().getResponse().getStatus();
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        };
        var first = CompletableFuture.supplyAsync(attempt);
        var second = CompletableFuture.supplyAsync(attempt);
        assertEquals(java.util.List.of(200, 400),
                java.util.stream.Stream.of(first.join(), second.join()).sorted().toList());
    }

    @Test
    void emailProofIsSingleUseAndOldMailboxCannotRecoverAfterReplacement() throws Exception {
        when(mail.available()).thenReturn(true);
        var actor = create();
        String address = "owner@example.test";
        Map<String, String> enroll = Map.of("email", address, "password", PASSWORD);
        send(SECURITY + "/code", actor.token(), enroll, 200);
        String code = latestCode(address);
        send(PUBLIC + "verify", null, Map.of("email", address, "code", code), 400);
        Map<String, String> confirmation = Map.of("email", address, "password", PASSWORD, "code", code);
        send(SECURITY + "/email", actor.token(), confirmation, 200);
        send(SECURITY + "/email", actor.token(), confirmation, 400);

        send(PUBLIC + "code", null, Map.of("email", address), 200);
        String outstanding = latestCode(address);
        String replacement = "replacement@example.test";
        send(SECURITY + "/code", actor.token(), Map.of("email", replacement, "password", PASSWORD), 200);
        send(SECURITY + "/email", actor.token(), Map.of("email", replacement, "password", PASSWORD,
                "code", latestCode(replacement)), 200);
        send(PUBLIC + "verify", null, Map.of("email", address, "code", outstanding), 400);
        send(PUBLIC + "code", null, Map.of("email", replacement), 200);
        var proof = Map.of("email", replacement, "code", latestCode(replacement));
        assertEquals(actor.username(), send(PUBLIC + "verify", null, proof, 200).path("username").asText());
        send(PUBLIC + "verify", null, proof, 400);
    }

    private String latestCode(String recipient) {
        var body = events.stream(RecoveryMail.Letter.class)
                .filter(letter -> recipient.equals(letter.recipient()))
                .reduce((previous, next) -> next).orElseThrow().body();
        var matcher = java.util.regex.Pattern.compile("[0-9]{8}").matcher(body);
        assertTrue(matcher.find());
        return matcher.group();
    }

    @Test
    void mailRequestsAreUniformAndThrottledWithoutClaimingDelivery() throws Exception {
        var actor = create();
        var user = users.findById(actor.userId()).orElseThrow();
        user.setRecoveryEmail("verified@example.test");
        users.saveAndFlush(user);
        when(mail.available()).thenReturn(true);
        Map<String, String> existing = Map.of("email", user.getRecoveryEmail());
        var known = send(PUBLIC + "code", null, existing, 200);
        var unknown = send(PUBLIC + "code", null, Map.of("email", UUID.randomUUID() + "@example.test"), 200);
        assertEquals(known, unknown);
        send(PUBLIC + "code", null, existing, 429);
        send(PUBLIC + "verify", null, Map.of("email", user.getRecoveryEmail(), "code", "invalid"), 400);
        send("/api/auth/register", null, Map.of("username","incomplete","password",PASSWORD,"name","未验证",
                "phone","11111111097","email","empty@example.test","emailCode","11111111"), 400);
        assertTrue(users.findByUsername("incomplete").isEmpty());
    }
}
