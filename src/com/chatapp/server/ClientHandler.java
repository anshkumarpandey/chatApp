package com.chatapp.server;

import com.chatapp.dao.AuditDAO;
import com.chatapp.dao.MessageDAO;
import com.chatapp.dao.UserDAO;
import com.chatapp.db.DatabaseManager;
import com.chatapp.model.ChatMessage;
import com.chatapp.model.User;
import com.chatapp.protocol.ChatProtocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Handles one connected chat client over a socket.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ChatServer server;
    private final UserDAO userDAO = new UserDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private final AuditDAO auditDAO = new AuditDAO();

    private PrintWriter out;
    private User authenticatedUser;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        String clientIp = socket.getInetAddress().getHostAddress();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
            out = new PrintWriter(socket.getOutputStream(), true);
            socket.setKeepAlive(true);
            send(ChatProtocol.welcome());
            try {
                auditDAO.log(AuditDAO.CONNECTION_OPEN, null, null, clientIp, "Client connected");
            } catch (SQLException e) {
                System.err.println("Audit log failed: " + e.getMessage());
            }

            String line;
            while ((line = in.readLine()) != null) {
                handleLine(line.trim(), clientIp);
            }
        } catch (IOException e) {
            System.err.println("Client I/O error (" + clientIp + "): " + e.getMessage());
        } finally {
            disconnect(clientIp);
        }
    }

    private void handleLine(String line, String clientIp) {
        if (line.isEmpty()) {
            return;
        }
        String[] parts = ChatProtocol.parse(line);
        String command = ChatProtocol.command(parts).toUpperCase();

        try {
            switch (command) {
                case "AUTH" -> handleAuth(parts, clientIp, false);
                case "REGISTER" -> handleAuth(parts, clientIp, true);
                case "CHAT" -> handleChat(parts, clientIp);
                case "LOGOUT" -> {
                    send(ChatProtocol.logoutOk());
                    try {
                        socket.close();
                    } catch (IOException ignored) {
                    }
                }
                case "PING" -> send(ChatProtocol.pong());
                default -> send(ChatProtocol.error("Unknown command: " + command));
            }
        } catch (SQLException e) {
            send(ChatProtocol.error("Database error: " + e.getMessage()));
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void handleAuth(String[] parts, String clientIp, boolean register) throws SQLException {
        if (parts.length < 3) {
            send(register ? ChatProtocol.registerFail("Username and password required")
                    : ChatProtocol.authFail("Username and password required"));
            return;
        }

        String username = ChatProtocol.unescape(parts[1]).trim();
        String password = ChatProtocol.unescape(parts[2]);

        if (username.isEmpty() || password.isEmpty()) {
            send(register ? ChatProtocol.registerFail("Username and password required")
                    : ChatProtocol.authFail("Username and password required"));
            return;
        }

        if (register) {
            if (userDAO.findByUsername(username).isPresent()) {
                auditDAO.log(AuditDAO.USER_REGISTER, null, username, clientIp, "Failed - username taken");
                send(ChatProtocol.registerFail("Username already exists"));
                return;
            }
            User user = userDAO.register(username, password);
            completeLogin(user, clientIp, true);
            send(ChatProtocol.registerOk(user.getId(), user.getUsername()));
            return;
        }

        Optional<User> userOpt = userDAO.findByUsername(username);
        if (userOpt.isEmpty() || !userDAO.authenticate(username, password)) {
            auditDAO.log(AuditDAO.LOGIN_FAILURE, null, username, clientIp, "Invalid credentials");
            send(ChatProtocol.authFail("Invalid username or password"));
            return;
        }

        if (server.isUserOnline(username)) {
            auditDAO.log(AuditDAO.LOGIN_FAILURE, null, username, clientIp, "Already logged in");
            send(ChatProtocol.authFail("User already connected"));
            return;
        }

        completeLogin(userOpt.get(), clientIp, false);
        send(ChatProtocol.authOk(authenticatedUser.getId(), authenticatedUser.getUsername()));
    }

    private void completeLogin(User user, String clientIp, boolean isRegister) throws SQLException {
        authenticatedUser = user;
        userDAO.updateLastLogin(user.getId());
        server.registerClient(user.getUsername(), this);

        if (isRegister) {
            auditDAO.log(AuditDAO.USER_REGISTER, user.getId(), user.getUsername(), clientIp, "Registration successful");
        }
        auditDAO.log(AuditDAO.LOGIN_SUCCESS, user.getId(), user.getUsername(), clientIp, "Login successful");
        auditDAO.log(AuditDAO.USER_JOIN, user.getId(), user.getUsername(), clientIp, "Joined chat room");

        sendHistory();
        server.broadcast(ChatProtocol.userJoined(user.getUsername()), this);
        server.broadcastOnlineUsers();
    }

    private void sendHistory() throws SQLException {
        List<ChatMessage> recent = messageDAO.getRecentMessages(50);
        for (ChatMessage msg : recent) {
            send(ChatProtocol.historyMessage(msg.getUsername(), msg.getSentAt(), msg.getContent()));
        }
    }

    private void handleChat(String[] parts, String clientIp) throws SQLException {
        if (authenticatedUser == null) {
            send(ChatProtocol.error("Not authenticated"));
            return;
        }
        if (parts.length < 2) {
            send(ChatProtocol.error("Empty message"));
            return;
        }

        String content = ChatProtocol.unescape(parts[1]).trim();
        if (content.isEmpty()) {
            return;
        }

        ChatMessage saved = messageDAO.save(
                authenticatedUser.getId(),
                authenticatedUser.getUsername(),
                content);

        auditDAO.log(AuditDAO.MESSAGE_SENT,
                authenticatedUser.getId(),
                authenticatedUser.getUsername(),
                clientIp,
                "Message length=" + content.length());

        server.broadcast(ChatProtocol.messageBroadcast(
                saved.getUsername(),
                saved.getSentAt(),
                saved.getContent()), null);
    }

    private void disconnect(String clientIp) {
        if (authenticatedUser != null) {
            try {
                auditDAO.log(AuditDAO.USER_LEAVE,
                        authenticatedUser.getId(),
                        authenticatedUser.getUsername(),
                        clientIp,
                        "Left chat room");
                auditDAO.log(AuditDAO.LOGOUT,
                        authenticatedUser.getId(),
                        authenticatedUser.getUsername(),
                        clientIp,
                        "Disconnected");
            } catch (SQLException e) {
                System.err.println("Audit log failed: " + e.getMessage());
            }
            server.unregisterClient(authenticatedUser.getUsername(), this);
            server.broadcast(ChatProtocol.userLeft(authenticatedUser.getUsername()), this);
            server.broadcastOnlineUsers();
        } else {
            try {
                auditDAO.log(AuditDAO.CONNECTION_CLOSE, null, null, clientIp, "Unauthenticated disconnect");
            } catch (SQLException e) {
                System.err.println("Audit log failed: " + e.getMessage());
            }
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        server.removeHandler(this);
    }

    public void send(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    public String getUsername() {
        return authenticatedUser != null ? authenticatedUser.getUsername() : null;
    }
}
