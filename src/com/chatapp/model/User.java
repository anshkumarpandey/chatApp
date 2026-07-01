package com.chatapp.model;

import java.time.LocalDateTime;

public class User {

    private final int id;
    private final String username;
    private final String passwordHash;
    private final String salt;
    private final LocalDateTime createdAt;
    private final LocalDateTime lastLogin;

    public User(int id, String username, String passwordHash, String salt,
                LocalDateTime createdAt, LocalDateTime lastLogin) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.createdAt = createdAt;
        this.lastLogin = lastLogin;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getSalt() {
        return salt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getLastLogin() {
        return lastLogin;
    }
}
