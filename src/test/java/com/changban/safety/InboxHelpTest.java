package com.changban.safety;

import com.changban.common.security.JwtUtil;
import com.changban.family.entity.FamilyBind;
import com.changban.family.repository.FamilyBindRepository;
import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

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
@Timeout(30)
class InboxHelpTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JwtUtil jwt;
    @Autowired private UserRepository users;
    @Autowired private FamilyBindRepository bindings;
    private User parent, first, second;
    private String path;

    @BeforeEach
    void init() throws Exception {
        parent = account("ELDER");
        first = account("FAMILY");
        second = account("FAMILY");
        for (User child : List.of(first, second)) {
            FamilyBind b = new FamilyBind();
            b.setFamilyId(child.getId());
            b.setElderId(parent.getId());
            b.setStatus("BOUND");
            b.setCreateTime(LocalDateTime.now());
            b.setInitiatorRole("ROLE_FAMILY");
            bindings.saveAndFlush(b);
        }
        byte[] result = mvc.perform(post("/api/help/log").header("Authorization", token(parent)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        path = "/api/help/log/" + json.readTree(result).get("id").asLong();
    }

    @Test
    void simultaneousClaimsHaveOneWinnerWhoAloneCanContactOrRelease() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier gate = new CyclicBarrier(2);
        try {
            var futures = pool.invokeAll(List.<Callable<Integer>>of(
                    () -> { gate.await(); return update(first, "claim"); },
                    () -> { gate.await(); return update(second, "claim"); }));
            int a = futures.get(0).get(), b = futures.get(1).get();
            assertTrue(a == 200 && b == 409 || a == 409 && b == 200);
            User winner = a == 200 ? first : second, other = a == 200 ? second : first;
            assertEquals(winner.getId().longValue(), log().get("claimedBy").asLong());
            for (String action : List.of("contact", "release", "status")) {
                assertEquals(409, update(other, action));
            }
            assertEquals(200, update(winner, "release"));
            assertTrue(log().path("claimedBy").isNull());
            assertEquals(200, update(other, "claim"));
            assertEquals(409, update(winner, "status"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void onlyBoundChildrenAdvanceAndTheParentSeesAnOrderedTimeline() throws Exception {
        assertEquals(403, update(account("FAMILY"), "claim"));
        assertEquals(403, update(parent, "claim"));
        assertEquals(409, update(first, "contact"));
        assertEquals(200, update(first, "claim?revision=0"));
        assertEquals(409, update(first, "release?revision=0"));
        assertEquals(200, update(first, "contact"));
        assertEquals("pending", log().get("status").asText());
        assertFalse(log().get("contactedAt").isNull());
        assertEquals(200, update(first, "status"));
        assertEquals(200, update(first, "status"));
        assertEquals(409, update(second, "status"));
        JsonNode result = log();
        assertEquals("DONE", result.get("status").asText());
        assertEquals(first.getId().longValue(), result.get("completedBy").asLong());
        assertEquals(3, result.get("progress").size());
        assertEquals("claimed", result.at("/progress/0/eventAction").asText());
        assertEquals("contacted", result.at("/progress/1/eventAction").asText());
        assertEquals("done", result.at("/progress/2/eventAction").asText());
        assertEquals(first.getName(), result.at("/progress/2/actorName").asText());
    }

    @Test
    void revokingAnActiveHandlerReleasesWithoutClosingOrLosingHistory() throws Exception {
        assertEquals(200, update(first, "claim"));
        assertEquals(200, update(first, "contact"));
        mvc.perform(delete("/api/family/bind/member/" + first.getId()).header("Authorization", token(parent)))
                .andExpect(status().isOk());
        assertEquals(403, update(first, "status"));
        JsonNode after = log();
        assertEquals("pending", after.get("status").asText());
        assertTrue(after.get("claimedBy").isNull());
        assertTrue(after.get("contactedAt").isNull());
        assertEquals("unbound", after.at("/progress/2/eventAction").asText());
        assertEquals(200, update(second, "claim"));
        assertEquals(200, update(second, "status"));
        assertEquals(second.getId().longValue(), log().get("completedBy").asLong());
    }

    private String token(User u) {
        return "Bearer " + jwt.generateToken(u.getId(), u.getUsername(), u.getRole());
    }

    private int update(User actor, String action) throws Exception {
        return mvc.perform(put(path + "/" + action).header("Authorization", token(actor))
                .contentType("application/json").content("{\"status\":\"DONE\"}"))
                .andReturn().getResponse().getStatus();
    }

    private JsonNode log() throws Exception {
        return json.readTree(mvc.perform(get("/api/help/logs/" + parent.getId())
                .header("Authorization", token(parent))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray()).get(0);
    }

    private User account(String role) {
        User u = new User();
        u.setUsername(UUID.randomUUID().toString());
        u.setName(u.getUsername());
        u.setPassword("test-username-only");
        u.setRole("ROLE_" + role);
        return users.saveAndFlush(u);
    }
}
