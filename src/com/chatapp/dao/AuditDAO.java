package com.chatapp.dao;

import com.chatapp.db.DatabaseManager;
import com.chatapp.model.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists audit events for login, logout, messaging, and server activity.
 * Passwords are never written to audit logs.
 */
public class AuditDAO {

    public static final String USER_REGISTER = "USER_REGISTER";
    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_FAILURE = "LOGIN_FAILURE";
    public static final String LOGOUT = "LOGOUT";
    public static final String MESSAGE_SENT = "MESSAGE_SENT";
    public static final String CONNECTION_OPEN = "CONNECTION_OPEN";
    public static final String CONNECTION_CLOSE = "CONNECTION_CLOSE";
    public static final String SERVER_START = "SERVER_START";
    public static final String SERVER_STOP = "SERVER_STOP";
    public static final String USER_JOIN = "USER_JOIN";
    public static final String USER_LEAVE = "USER_LEAVE";

    public void log(String eventType, Integer userId, String username,
                    String ipAddress, String details) throws SQLException {
        String sql = """
                INSERT INTO audit_logs (event_type, user_id, username, ip_address, details)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, eventType);
            if (userId != null) {
                ps.setInt(2, userId);
            } else {
                ps.setNull(2, java.sql.Types.INTEGER);
            }
            ps.setString(3, username);
            ps.setString(4, ipAddress);
            ps.setString(5, details);
            ps.executeUpdate();
        }
        System.out.println("[AUDIT] " + eventType
                + (username != null ? " user=" + username : "")
                + (ipAddress != null ? " ip=" + ipAddress : "")
                + (details != null ? " details=" + details : ""));
    }

    public List<AuditLog> getRecentLogs(int limit) throws SQLException {
        String sql = """
                SELECT id, event_type, user_id, username, ip_address, details, created_at
                FROM audit_logs
                ORDER BY created_at DESC
                LIMIT ?
                """;
        List<AuditLog> logs = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(mapRow(rs));
                }
            }
        }
        return logs;
    }

    private AuditLog mapRow(ResultSet rs) throws SQLException {
        int userId = rs.getInt("user_id");
        Integer nullableUserId = rs.wasNull() ? null : userId;
        Timestamp created = rs.getTimestamp("created_at");
        return new AuditLog(
                rs.getInt("id"),
                rs.getString("event_type"),
                nullableUserId,
                rs.getString("username"),
                rs.getString("ip_address"),
                rs.getString("details"),
                created != null ? created.toLocalDateTime() : null);
    }
}
