package com.datastraw.roster;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

final class TestDatabase {
    private static final String ADMIN_URL = System.getenv().getOrDefault("TEST_DATABASE_ADMIN_URL",
            "jdbc:postgresql://localhost:5432/postgres");
    private static final String URL = System.getenv().getOrDefault("TEST_DATABASE_URL",
            "jdbc:postgresql://localhost:5432/smart_roster_test");
    private static final String USERNAME = System.getenv().getOrDefault("TEST_DATABASE_USERNAME", "postgres");
    private static final String PASSWORD = System.getenv().getOrDefault("TEST_DATABASE_PASSWORD", "root");

    private TestDatabase() {
    }

    static void ensure() {
        String databaseName = URL.substring(URL.lastIndexOf('/') + 1);
        if (databaseName.contains("?")) {
            databaseName = databaseName.substring(0, databaseName.indexOf('?'));
        }
        try (Connection connection = DriverManager.getConnection(ADMIN_URL, USERNAME, PASSWORD)) {
            try (PreparedStatement exists = connection.prepareStatement(
                    "SELECT 1 FROM pg_database WHERE datname = ?")) {
                exists.setString(1, databaseName);
                try (ResultSet resultSet = exists.executeQuery()) {
                    if (resultSet.next()) {
                        return;
                    }
                }
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE \"" + databaseName.replace("\"", "") + "\"");
            }
        } catch (Exception ignored) {
            // The datasource will surface a clear connection error if the database cannot be prepared.
        }
    }
}
