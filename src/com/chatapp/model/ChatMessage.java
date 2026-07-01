package com.chatapp.model;

import java.time.LocalDateTime;

public class ChatMessage {

    private final int id;
    private final int userId;
    private final String username;
    private final String content;
    private final LocalDateTime sentAt;

    public ChatMessage(int id, int userId, String username, String content, LocalDateTime sentAt) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.content = content;
        this.sentAt = sentAt;
    }

    public int getId() {
        return id;
    }

    public int getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }
}
