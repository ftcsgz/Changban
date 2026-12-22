package com.changban.notification;

import com.changban.common.security.JwtUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.notification.service.InboxService;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.config.import=optional:classpath:/inbox-test.properties",
        "spring.datasource.url=jdbc:h2:mem:inbox;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.flyway.enabled=false", "app.seed-demo-data=false"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = true, print = MockMvcPrint.NONE)
class InboxTest {
    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final String BOX = "/api/family/inbox";
    private static final String PENDING = "/api/family/pending-help";
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwt;
    @Autowired private UserRepository users;
    @Autowired private FamilyBindRepository bindings;
    @Autowired private InboxService inbox;
    @Autowired private TransactionTemplate transaction;
    private User parent, first, second;

    @BeforeEach
    void init() {
        parent = account("ELDER");
        first = account("FAMILY");
        second = account("FAMILY");
        bind(first);
        bind(second);
    }

    @Test
    void separateReceiptsAvoidDuplicateBindingsAndDoNotCopyContents() throws Exception {
        bind(first);
        call(parent, post("/api/family/messages"), Map.of("elderId", parent.getId(), "content", "private-text"));
        JsonNode feed = call(first, get(BOX));
        assertEquals(1, feed.path("items").size());
        assertFalse(feed.toString().contains("private-text"));
        assertEquals(0, unread(parent));
        assertEquals(1, unread(second));
        String read = BOX + "/" + feed.path("newestId").asLong() + "/read";
        request(second, put(read), null, 404);
        mvc.perform(get(BOX)).andExpect(status().isUnauthorized());
        assertEquals(1, call(first, put(read)).path("changed").asInt());
        assertEquals(0, call(first, put(read)).path("changed").asInt());
        assertEquals(0, unread(first));
        assertEquals(1, unread(second));
        assertEquals(0, call(first, get(BOX + "?unread=true")).path("items").size());
        assertEquals(1, call(first, get(BOX + "?category=message")).path("items").size());
        request(first, get(BOX + "?category=unknown"), null, 400);
    }

    @Test
    void paginationAndMarkAllRespectTheReadSnapshot() throws Exception {
        transaction.executeWithoutResult(tx -> {
            for (int i = 0; i < 21; i++) inbox.security(first.getId(), "账号设置已更新");
        });
        JsonNode page = call(first, get(BOX));
        assertEquals(20, page.path("items").size());
        JsonNode older = call(first, get(BOX + "?beforeId=" + page.path("nextBeforeId").asLong()));
        assertEquals(1, older.path("items").size());
        assertTrue(older.path("nextBeforeId").isNull());
        inbox.security(first.getId(), "账号安全设置已更新");
        assertEquals(21, call(first, put(BOX + "/read-all?throughId=" + page.get("newestId"))).path("changed").asInt());
        assertEquals(1, unread(first));
        assertEquals(0, unread(second));
    }

    @Test
    void rollbackAndDuplicateWeeklyJobsDoNotCreateExtraMessages() throws Exception {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        transaction.executeWithoutResult(tx -> {
            inbox.publishWeekly(parent.getId(), monday);
            tx.setRollbackOnly();
        });
        assertEquals(0, unread(parent));
        assertEquals(0, unread(first));
        inbox.publishWeekly(parent.getId(), monday);
        inbox.publishWeekly(parent.getId(), monday);
        assertEquals(1, unread(parent));
        assertEquals(1, unread(first));
        assertEquals(1, unread(second));
        assertEquals(monday.toString(), call(first, get(BOX)).at("/items/0/weekStart").asText());
    }

    @Test
    void anOldReceiptStaysHiddenAfterRebinding() throws Exception {
        call(parent, post("/api/safe/checkin"));
        long id = call(first, get(BOX)).get("newestId").asLong();
        call(first, delete("/api/family/bind/member/" + parent.getId()));
        request(first, put(BOX + "/" + id + "/read"), null, 404);
        assertEquals(0, unread(first));
        bind(first);
        assertEquals(0, unread(first));
        assertEquals(1, unread(second));
        assertEquals(0, call(first, get(BOX)).path("items").size());
    }

    @Test
    void everyBoundParentAppearsExactlyOnceAndReadNeverResolvesHelp() throws Exception {
        bind(first);
        call(parent, post("/api/help/log"));
        call(parent, post("/api/help/log"));
        call(first, put(BOX + "/read-all?throughId=" + call(first, get(BOX)).get("newestId")));
        assertEquals(0, unread(first));
        JsonNode rows = call(first, get(PENDING));
        assertEquals(1, rows.size());
        assertEquals(2, rows.at("/0/pendingCount").asInt());
        assertEquals(parent.getName(), rows.at("/0/name").asText());
        assertEquals(0, call(account("FAMILY"), get(PENDING)).size());
        request(parent, get(PENDING), null, 403);
    }

    @Test
    void bannerNamesTheHandlerOnlyForOneUnambiguousRequest() throws Exception {
        String path = "/api/help/log/" + call(parent, post("/api/help/log")).get("id");
        call(second, put(path + "/claim"));
        call(second, put(path + "/contact"));
        assertEquals(second.getName(), call(first, get(PENDING)).at("/0/handlerName").asText());
        call(parent, post("/api/help/log"));
        assertFalse(call(first, get(PENDING)).at("/0/handlerName").isTextual());
    }

    @Test
    void helpSummarySeparatesStagesForTheSameParent() throws Exception {
        bind(first);
        assertStages(0, 0, 0);
        String one = "/api/help/log/" + call(parent, post("/api/help/log")).get("id");
        String two = "/api/help/log/" + call(parent, post("/api/help/log")).get("id");
        call(parent, post("/api/help/log"));
        call(first, put(one + "/claim"));
        call(second, put(two + "/claim"));
        call(second, put(two + "/contact"));
        assertStages(1, 1, 1);
        call(second, put(two + "/release"));
        assertStages(2, 1, 0);
        call(first, put(one + "/status"), Map.of("status", "DONE"));
        assertStages(2, 0, 0);
    }

    private void assertStages(int waiting, int claimed, int contacted) throws Exception {
        JsonNode row = call(first, get(PENDING)).get(0);
        JsonNode insight = call(second, get("/api/family/insight/elder/" + parent.getId()));
        int total = waiting + claimed + contacted;
        assertEquals(total, row.get("pendingCount").asInt());
        assertEquals(total, insight.get("pendingHelpCount").asInt());
        for (JsonNode summary : new JsonNode[]{row, insight}) {
            assertEquals(waiting, summary.get("unclaimedCount").asInt());
            assertEquals(claimed, summary.get("claimedCount").asInt());
            assertEquals(contacted, summary.get("contactedCount").asInt());
            assertFalse(summary.has("claimedBy"));
        }
    }

    private int unread(User actor) throws Exception {
        return call(actor, get(BOX + "/unread-count")).get("unreadCount").asInt();
    }

    private User account(String role) {
        User u = new User();
        String id = "inbox" + NEXT.incrementAndGet();
        u.setUsername(id);
        u.setName(id);
        u.setPassword("test-username-only");
        u.setRole("ROLE_" + role);
        return users.saveAndFlush(u);
    }

    private void bind(User child) {
        FamilyBind b = new FamilyBind();
        b.setElderId(parent.getId());
        b.setFamilyId(child.getId());
        b.setInitiatorRole("ROLE_FAMILY");
        b.setStatus("BOUND");
        b.setCreateTime(LocalDateTime.now());
        bindings.saveAndFlush(b);
    }

    private JsonNode call(User u, MockHttpServletRequestBuilder req) throws Exception {
        return request(u, req, null, 200);
    }

    private JsonNode call(User u, MockHttpServletRequestBuilder req, Object body) throws Exception {
        return request(u, req, body, 200);
    }

    private JsonNode request(User u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        req.header("Authorization", "Bearer " + jwt.generateToken(u.getId(), u.getUsername(), u.getRole()));
        return json.readTree(mvc.perform(req).andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsByteArray());
    }
}
