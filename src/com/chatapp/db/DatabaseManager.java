package com.chatapp.db;

import com.chatapp.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC connection helper and schema bootstrap.
 */
public final class DatabaseManager {

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(
                    "MySQL JDBC driver not found. Add mysql-connector-j.jar to the classpath.");
        }
    }

    private DatabaseManager() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                DatabaseConfig.URL,
                DatabaseConfig.USER,
                DatabaseConfig.PASSWORD);
    }

    public static void initializeSchema() throws SQLException {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id            INT AUTO_INCREMENT PRIMARY KEY,
                        username      VARCHAR(50)  NOT NULL UNIQUE,
                        password_hash VARCHAR(128) NOT NULL,
                        salt          VARCHAR(64)  NOT NULL,
                        created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        last_login    TIMESTAMP    NULL
                    )""");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS messages (
                        id         INT AUTO_INCREMENT PRIMARY KEY,
                        user_id    INT          NOT NULL,
                        username   VARCHAR(50)  NOT NULL,
                        content    TEXT         NOT NULL,
                        sent_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                        INDEX idx_messages_sent_at (sent_at)
                    )""");

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS audit_logs (
                        id          INT AUTO_INCREMENT PRIMARY KEY,
                        event_type  VARCHAR(50)  NOT NULL,
                        user_id     INT          NULL,
                        username    VARCHAR(50)  NULL,
                        ip_address  VARCHAR(45)  NULL,
                        details     TEXT         NULL,
                        created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
                        INDEX idx_audit_event_type (event_type),
                        INDEX idx_audit_created_at (created_at)
                    )""");
        }
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }
}
