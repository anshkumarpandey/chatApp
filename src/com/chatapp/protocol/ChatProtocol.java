package com.chatapp.protocol;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/**
 * Simple line-based socket protocol. Fields are separated by '|' and escaped as needed.
 * Passwords travel only during AUTH/REGISTER and are never logged server-side.
 */
public final class ChatProtocol {

    public static final String DELIMITER = "|";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ChatProtocol() {
    }

    public static String auth(String username, String password) {
        return join("AUTH", username, password);
    }

    public static String register(String username, String password) {
        return join("REGISTER", username, password);
    }

    public static String chat(String message) {
        return join("CHAT", message);
    }

    public static String logout() {
        return "LOGOUT";
    }

    public static String authOk(int userId, String username) {
        return join("AUTH_OK", String.valueOf(userId), username);
    }

    public static String authFail(String reason) {
        return join("AUTH_FAIL", reason);
    }

    public static String registerOk(int userId, String username) {
        return join("REGISTER_OK", String.valueOf(userId), username);
    }

    public static String registerFail(String reason) {
        return join("REGISTER_FAIL", reason);
    }

    public static String messageBroadcast(String username, LocalDateTime sentAt, String content) {
        return join("MSG", username, sentAt.format(TIME_FORMAT), content);
    }

    public static String historyMessage(String username, LocalDateTime sentAt, String content) {
        return join("HIST", username, sentAt.format(TIME_FORMAT), content);
    }

    public static String userJoined(String username) {
        return join("JOIN", username);
    }

    public static String userLeft(String username) {
        return join("LEAVE", username);
    }

    public static String onlineUsers(String... usernames) {
        return join("ONLINE", String.join(",", usernames));
    }

    public static String error(String message) {
        return join("ERROR", message);
    }

    public static String logoutOk() {
        return "LOGOUT_OK";
    }

    public static String welcome() {
        return join("WELCOME", "ChatServer", "Send AUTH|username|password to login");
    }

    public static String pong() {
        return "PONG";
    }

    public static String[] parse(String line) {
        if (line == null || line.isBlank()) {
            return new String[0];
        }
        return line.split("\\|", -1);
    }

    public static String command(String[] parts) {
        return parts.length > 0 ? parts[0] : "";
    }

    private static String join(String... parts) {
        return String.join(DELIMITER, Arrays.stream(parts)
                .map(ChatProtocol::escape)
                .toArray(String[]::new));
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("|", "\\|");
    }

    public static String unescape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean escaping = false;
        for (char c : value.toCharArray()) {
            if (escaping) {
                sb.append(c);
                escaping = false;
            } else if (c == '\\') {
                escaping = true;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
