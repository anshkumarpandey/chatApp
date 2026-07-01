package com.chatapp.dao;

import com.chatapp.db.DatabaseManager;
import com.chatapp.model.ChatMessage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MessageDAO {

    public ChatMessage save(int userId, String username, String content) throws SQLException {
        String sql = "INSERT INTO messages (user_id, username, content) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            ps.setString(2, username);
            ps.setString(3, content);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    return new ChatMessage(id, userId, username, content, LocalDateTime.now());
                }
            }
        }
        throw new SQLException("Failed to save message");
    }

    public List<ChatMessage> getRecentMessages(int limit) throws SQLException {
        String sql = """
                SELECT id, user_id, username, content, sent_at
                FROM messages
                ORDER BY sent_at DESC
                LIMIT ?
                """;
        List<ChatMessage> messages = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    messages.add(0, mapRow(rs));
                }
            }
        }
        return messages;
    }

    private ChatMessage mapRow(ResultSet rs) throws SQLException {
        Timestamp sentAt = rs.getTimestamp("sent_at");
        return new ChatMessage(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("content"),
                sentAt != null ? sentAt.toLocalDateTime() : LocalDateTime.now());
    }
}
