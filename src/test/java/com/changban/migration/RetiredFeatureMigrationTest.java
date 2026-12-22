package com.changban.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetiredFeatureMigrationTest {

    @Test
    void appliesRetiredFeatureMigrationWithoutTouchingCoreContactData() throws Exception {
        String databaseUrl = "jdbc:h2:mem:retired_features_migration;MODE=MySQL;DB_CLOSE_DELAY=-1";
        createPreMigrationSchema(databaseUrl);

        Path migrationDirectory = Files.createTempDirectory("changban-migration-");
        try {
            Files.copy(
                    Path.of("src", "main", "resources", "db", "migration", "V15__remove_legacy_community_features.sql"),
                    migrationDirectory.resolve("V15__remove_legacy_community_features.sql"));

            Flyway flyway = Flyway.configure()
                    .dataSource(databaseUrl, "sa", "")
                    .locations("filesystem:" + migrationDirectory.toAbsolutePath())
                    .baselineOnMigrate(true)
                    .baselineVersion("14")
                    .load();

            flyway.migrate();

            try (Connection connection = DriverManager.getConnection(databaseUrl, "sa", "")) {
                assertEquals("OTHER", readContactType(connection));
                assertFalse(tableExists(connection, "event_registration"));
                assertFalse(tableExists(connection, "community_event"));
                assertFalse(tableExists(connection, "mutual_aid_task"));
                assertFalse(tableExists(connection, "notice"));
            }
        } finally {
            deleteDirectory(migrationDirectory);
        }
    }

    private void createPreMigrationSchema(String databaseUrl) throws Exception {
        try (Connection connection = DriverManager.getConnection(databaseUrl, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE emergency_contact (contact_type VARCHAR(32))");
            statement.execute("INSERT INTO emergency_contact (contact_type) VALUES ('COMMUNITY')");
            statement.execute("CREATE TABLE event_registration (id BIGINT)");
            statement.execute("CREATE TABLE community_event (id BIGINT)");
            statement.execute("CREATE TABLE mutual_aid_task (id BIGINT)");
            statement.execute("CREATE TABLE notice (id BIGINT)");
        }
    }

    private String readContactType(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT contact_type FROM emergency_contact")) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private boolean tableExists(Connection connection, String tableName) throws Exception {
        try (ResultSet result = connection.getMetaData().getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"})) {
            return result.next();
        }
    }

    private void deleteDirectory(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    throw new IllegalStateException("无法清理迁移测试临时目录", exception);
                }
            });
        }
    }
}
