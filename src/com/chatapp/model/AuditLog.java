package com.chatapp.model;

import java.time.LocalDateTime;

public class AuditLog {

    private final int id;
    private final String eventType;
    private final Integer userId;
    private final String username;
    private final String ipAddress;
    private final String details;
    private final LocalDateTime createdAt;

    public AuditLog(int id, String eventType, Integer userId, String username,
                    String ipAddress, String details, LocalDateTime createdAt) {
        this.id = id;
        this.eventType = eventType;
        this.userId = userId;
        this.username = username;
        this.ipAddress = ipAddress;
        this.details = details;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public String getEventType() {
        return eventType;
    }

    public Integer getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getDetails() {
        return details;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
