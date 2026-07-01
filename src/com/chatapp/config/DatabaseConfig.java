package com.chatapp.config;

/**
 * MySQL connection settings. Override via environment variables or JVM properties.
 */
public final class DatabaseConfig {

    public static final String URL = get("CHAT_DB_URL",
            "jdbc:mysql://localhost:3306/chat_app?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    public static final String USER="chatuser";
    public static final String PASSWORD = "Anshpandey@1";

    private DatabaseConfig() {
    }

    private static String get(String envKey, String defaultValue) {
        String value = System.getenv(envKey);
        if (value != null && !value.isBlank()) {
            return value;
        }
        value = System.getProperty(envKey);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return defaultValue;
    }
}
