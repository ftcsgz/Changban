package com.changban.migration;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FamilyBindingMigrationTest {

    @Test
    void v17RetainsConfirmedRelationshipsAndExpiresOnlyUndirectedPendingRequests() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:bind_v17;MODE=MySQL", "sa", "");
             var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE family_bind (id BIGINT PRIMARY KEY, family_id BIGINT, elder_id BIGINT, "
                    + "status VARCHAR(255), initiator_role VARCHAR(32))");
            sql.execute("CREATE TABLE daily_safe_log (user_id BIGINT, log_date DATE)");
            sql.execute("CREATE TABLE help_log (user_id BIGINT, status VARCHAR(255))");
            sql.execute("CREATE TABLE health_record (id BIGINT, user_id BIGINT, type VARCHAR(255), record_date DATE)");
            sql.execute("INSERT INTO family_bind (id, status, initiator_role) VALUES "
                    + "(1,'BOUND',NULL), (2,'REJECTED',NULL), (3,'PENDING',NULL), "
                    + "(4,'PENDING',' '), (5,'PENDING','ROLE_ELDER'), (6,'PENDING','ROLE_FAMILY')");
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V17__expire_undirected_bind_requests.sql"));

            try (var rows = sql.executeQuery("SELECT status FROM family_bind ORDER BY id")) {
                for (String expected : new String[]{"BOUND", "REJECTED", "EXPIRED", "EXPIRED", "PENDING", "PENDING"}) {
                    assertTrue(rows.next());
                    assertEquals(expected, rows.getString(1));
                }
                assertFalse(rows.next());
            }
        }
    }
}
