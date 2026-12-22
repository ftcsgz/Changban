package com.changban.realtime.service;

import com.changban.common.security.JwtUtil;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.config.import=optional:classpath:/family-event-test-only.properties",
        "spring.datasource.url=jdbc:h2:mem:family_events;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.flyway.enabled=false",
        "app.seed-demo-data=false"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = true, print = MockMvcPrint.NONE)
@Timeout(45)
class FamilyEventStreamTest {
    private static final String EVENTS = "/api/family/events";
    private static final String BIND = "/api/family/bind";
    private static final AtomicInteger NEXT_ACCOUNT = new AtomicInteger();

    @LocalServerPort private int port;
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private JwtUtil jwt;
    @Autowired private ObjectMapper json;
    @Autowired private TransactionTemplate transaction;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private FamilyEventStream stream;
    @Value("${jwt.secret}") private String secret;

    @Test
    void anonymousQueryOnlyAndRetiredAccountsCannotOpenStreams() throws Exception {
        mvc.perform(get(EVENTS).accept(MediaType.TEXT_EVENT_STREAM)).andExpect(status().isUnauthorized());
        mvc.perform(get(EVENTS).param("token", token(user("ELDER")))).andExpect(status().isUnauthorized());
        mvc.perform(get(EVENTS).header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(get(EVENTS).header("Authorization", "Bearer " + token(user("ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void readyAndHeartbeatAreImmediateAndRollbackNeverReachesTheWire() throws Exception {
        User elder = user("ELDER");
        try (Feed feed = connect(elder)) {
            transaction.executeWithoutResult(status -> {
                events.publishEvent(FamilyChange.care("message", elder.getId(), elder.getId(), "created"));
                status.setRollbackOnly();
            });
            stream.heartbeat();
            assertEquals(":keep-alive", feed.frame());
            call(elder, post("/api/safe/checkin"), null);
            feed.expect("checkin", "created", elder, elder);
            call(elder, post("/api/safe/checkin"), null);
            call(elder, post("/api/help/log"), null);
            feed.expect("help", "created", elder, elder);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void bindingOnlyReachesBothPartiesAndUnbindingImmediatelyStopsCareNotices(boolean sentByElder) throws Exception {
        User elder = user("ELDER");
        User family = user("FAMILY");
        User sender = sentByElder ? elder : family;
        User recipient = sentByElder ? family : elder;
        User sibling = user("FAMILY");
        long siblingRequest = request(sibling, elder);
        handle(elder, siblingRequest, "accept");
        try (Feed parent = connect(elder); Feed child = connect(family); Feed other = connect(sibling)) {
            long first = request(sender, recipient);
            expectBoth(parent, child, "requested", elder, sender);
            call(sender, delete(BIND + "/request/" + first), null);
            expectBoth(parent, child, "withdrawn", elder, sender);
            handle(recipient, request(sender, recipient), "reject");
            expectBoth(parent, child, "requested", elder, sender);
            expectBoth(parent, child, "rejected", elder, recipient);
            long third = request(sender, recipient);
            expectBoth(parent, child, "requested", elder, sender);
            message(elder, elder);
            parent.expect("message", "created", elder, elder);
            other.expect("message", "created", elder, elder);
            handle(recipient, third, "accept");
            expectBoth(parent, child, "accepted", elder, recipient);
            message(family, elder);
            for (Feed feed : new Feed[]{parent, child, other}) {
                feed.expect("message", "created", elder, family);
            }
            call(sender, delete(BIND + "/member/" + recipient.getId()), null);
            expectBoth(parent, child, "unbound", elder, sender);
            message(elder, elder);
            parent.expect("message", "created", elder, elder);
            other.expect("message", "created", elder, elder);
            // A new request is a delivery barrier: no message from either unbound period may precede it.
            request(sender, recipient);
            expectBoth(parent, child, "requested", elder, sender);
        }
    }

    @Test
    void checkinHelpAndReminderChangesReachTheSenderAndEveryBoundTabWithoutContent() throws Exception {
        User elder = user("ELDER");
        User child = user("FAMILY");
        handle(elder, request(child, elder), "accept");
        try (Feed parent = connect(elder); Feed first = connect(child); Feed second = connect(child)) {
            call(elder, post("/api/safe/checkin"), null);
            long helpId = call(elder, post("/api/help/log"), null).get("id").asLong();
            call(child, put("/api/help/log/" + helpId + "/status"), Map.of("status", "DONE"));
            String path = "/api/health/reminders";
            long reminder = call(child, post(path), Map.of("userId", elder.getId(), "medicineName", "private",
                    "reminderTime", "08:00")).get("id").asLong();
            call(elder, post(path), Map.of("id", reminder, "userId", elder.getId(), "medicineName", "private",
                    "reminderTime", "09:00"));
            call(elder, post(path + "/" + reminder + "/taken"), null);
            call(child, delete(path + "/" + reminder), null);
            for (Feed feed : new Feed[]{parent, first, second}) {
                feed.expect("checkin", "created", elder, elder);
                feed.expect("help", "created", elder, elder);
                feed.expect("help", "done", elder, child);
                feed.expect("reminder", "created", elder, child);
                feed.expect("reminder", "updated", elder, elder);
                feed.expect("reminder", "taken", elder, elder);
                feed.expect("reminder", "deleted", elder, child);
            }
        }
    }

    @Test
    void reconnectingEvictsTheOldestTabsInsteadOfRejectingTheCurrentPage() throws Exception {
        User elder = user("ELDER");
        var tabs = new ArrayList<Feed>();
        try {
            for (int i = 0; i < 10; i++) {
                tabs.add(connect(elder));
            }
            assertNull(tabs.get(0).nextDataLine());
            assertNull(tabs.get(1).nextDataLine());
            message(elder, elder);
            for (Feed tab : tabs.subList(2, tabs.size())) {
                tab.expect("message", "created", elder, elder);
            }
        } finally {
            for (Feed tab : tabs) {
                tab.close();
            }
        }
    }

    @Test
    void expirationCompletesAsyncResponseAndNoFurtherDataIsSent() throws Exception {
        User elder = user("ELDER");
        JwtUtil shortLived = new JwtUtil();
        ReflectionTestUtils.setField(shortLived, "secret", secret);
        ReflectionTestUtils.setField(shortLived, "expiration", 3000L);
        String temporary = shortLived.generateToken(elder.getId(), elder.getUsername(), elder.getRole());
        try (Feed feed = new Feed(temporary)) {
            assertNull(feed.nextDataLine());
        }
        mvc.perform(get(EVENTS).header("Authorization", "Bearer " + temporary)).andExpect(status().isUnauthorized());
    }

    private void expectBoth(Feed parent, Feed child, String action, User elder, User actor) throws IOException {
        parent.expect("binding", action, elder, actor);
        child.expect("binding", action, elder, actor);
    }

    private long request(User sender, User recipient) throws Exception {
        boolean sentByElder = "ROLE_ELDER".equals(sender.getRole());
        String endpoint = sentByElder ? "/request-by-elder" : "/request";
        String phoneKey = sentByElder ? "familyPhone" : "elderPhone";
        call(sender, post(BIND + endpoint), Map.of(phoneKey, recipient.getPhone()));
        return call(sender, get(BIND + "/outgoing"), null).get(0).get("id").asLong();
    }

    private void handle(User recipient, long id, String action) throws Exception {
        call(recipient, post(BIND + "/handle/" + id), Map.of("action", action));
    }

    private void message(User actor, User elder) throws Exception {
        call(actor, post("/api/family/messages"), Map.of("elderId", elder.getId(), "content", "private"));
    }

    private User user(String role) {
        int suffix = NEXT_ACCOUNT.incrementAndGet();
        User user = new User();
        user.setUsername("stream" + suffix);
        user.setName("test" + suffix);
        user.setRole("ROLE_" + role);
        user.setPhone("10000000%03d".formatted(suffix));
        user.setPassword("unused-in-token-tests");
        return users.saveAndFlush(user);
    }

    private String token(User user) {
        return jwt.generateToken(user.getId(), user.getUsername(), user.getRole());
    }

    private Feed connect(User user) throws IOException {
        return new Feed(token(user));
    }

    private JsonNode call(User actor, MockHttpServletRequestBuilder request, Object body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        }
        return json.readTree(mvc.perform(request.header("Authorization", "Bearer " + token(actor)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    /** A real loopback HTTP stream also exercises MVC buffering, servlet timeouts and async redispatch. */
    private final class Feed implements AutoCloseable {
        private final HttpURLConnection connection;
        private final BufferedReader reader;

        Feed(String bearer) throws IOException {
            connection = (HttpURLConnection) URI.create("http://127.0.0.1:" + port + EVENTS).toURL().openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
            connection.setRequestProperty("Accept", "text/event-stream");
            assertEquals(200, connection.getResponseCode());
            assertTrue(connection.getContentType().startsWith("text/event-stream"));
            assertEquals("no", connection.getHeaderField("X-Accel-Buffering"));
            assertTrue(connection.getHeaderField("Cache-Control").contains("no-store"));
            reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
            assertEquals(json.readTree("{\"type\":\"ready\",\"elderId\":null,\"actorId\":null}"), data());
        }

        String frame() throws IOException {
            String line = reader.readLine();
            if (line != null) {
                assertEquals("", reader.readLine());
            }
            return line;
        }

        String nextDataLine() throws IOException {
            String line = frame();
            while (line != null && line.startsWith(":")) {
                line = frame();
            }
            return line;
        }

        JsonNode data() throws IOException {
            String line = nextDataLine();
            assertNotNull(line);
            assertTrue(line.startsWith("data:"));
            return json.readTree(line.substring(5));
        }

        void expect(String type, String action, User elder, User actor) throws IOException {
            JsonNode expected = json.createObjectNode().put("type", type).put("action", action)
                    .put("elderId", elder.getId().longValue()).put("actorId", actor.getId().longValue());
            assertEquals(json.readTree(expected.toString()), data());
        }

        @Override
        public void close() throws IOException {
            connection.disconnect();
            reader.close();
        }
    }
}
