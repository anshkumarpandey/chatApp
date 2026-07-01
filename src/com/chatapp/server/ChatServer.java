package com.chatapp.server;

import com.chatapp.dao.AuditDAO;
import com.chatapp.db.DatabaseManager;
import com.chatapp.util.NetworkUtils;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Multi-threaded TCP chat server with JDBC persistence and audit logging.
 */
public class ChatServer {

    public static final int DEFAULT_PORT = 5000;

    private final int port;
    private final Map<String, ClientHandler> onlineUsers = new ConcurrentHashMap<>();
    private final List<ClientHandler> handlers = new ArrayList<>();
    private final AuditDAO auditDAO = new AuditDAO();
    private final ExecutorService threadPool = Executors.newCachedThreadPool();

    private ServerSocket serverSocket;
    private volatile boolean running;

    public ChatServer(int port) {
        this.port = port;
    }

    public void start() throws IOException, SQLException {
        if (!DatabaseManager.testConnection()) {
            throw new IOException("Cannot connect to MySQL. Check DatabaseConfig and ensure chat_app database exists.");
        }
        DatabaseManager.initializeSchema();
        auditDAO.log(AuditDAO.SERVER_START, null, null, null, "Port " + port + " on 0.0.0.0");

        // Bind to all network interfaces so LAN and internet clients can connect.
        serverSocket = new ServerSocket(port, 50, InetAddress.getByName("0.0.0.0"));
        running = true;
        NetworkUtils.printServerNetworkInfo(port);

        SwingUtilities.invokeLater(() -> new ServerInfoFrame(port).setVisible(true));

        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, this);
                synchronized (handlers) {
                    handlers.add(handler);
                }
                threadPool.execute(handler);
            } catch (IOException e) {
                if (running) {
                    System.err.println("Accept error: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        try {
            auditDAO.log(AuditDAO.SERVER_STOP, null, null, null, "Server shutting down");
        } catch (SQLException e) {
            System.err.println("Audit log failed: " + e.getMessage());
        }
        synchronized (handlers) {
            for (ClientHandler handler : new ArrayList<>(handlers)) {
                try {
                    handler.send(com.chatapp.protocol.ChatProtocol.error("Server shutting down"));
                } catch (Exception ignored) {
                }
            }
        }
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing server socket: " + e.getMessage());
        }
        threadPool.shutdownNow();
        System.out.println("Chat server stopped");
    }

    public synchronized void registerClient(String username, ClientHandler handler) {
        onlineUsers.put(username, handler);
    }

    public synchronized void unregisterClient(String username, ClientHandler handler) {
        ClientHandler current = onlineUsers.get(username);
        if (current == handler) {
            onlineUsers.remove(username);
        }
    }

    public synchronized boolean isUserOnline(String username) {
        return onlineUsers.containsKey(username);
    }

    public synchronized void removeHandler(ClientHandler handler) {
        handlers.remove(handler);
    }

    public synchronized void broadcast(String message, ClientHandler exclude) {
        for (ClientHandler handler : onlineUsers.values()) {
            if (handler != exclude) {
                handler.send(message);
            }
        }
    }

    public synchronized void broadcastOnlineUsers() {
        String[] names = onlineUsers.keySet().toArray(new String[0]);
        String payload = com.chatapp.protocol.ChatProtocol.onlineUsers(names);
        for (ClientHandler handler : onlineUsers.values()) {
            handler.send(payload);
        }
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        ChatServer server = new ChatServer(port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));

        try {
            server.start();
        } catch (Exception e) {
            System.err.println("Server failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
