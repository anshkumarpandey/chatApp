package com.chatapp.client;

import com.chatapp.protocol.ChatProtocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * Socket client that communicates with {@link com.chatapp.server.ChatServer}.
 */
public class ChatClient {

    private final String host;
    private final int port;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Thread readerThread;
    private volatile boolean connected;

    private Consumer<String> onMessage;
    private Consumer<String> onDisconnected;
    private Consumer<String> onError;

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void connect() throws IOException {
        socket = new Socket(host, port);
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        connected = true;

        readerThread = new Thread(this::readLoop, "chat-client-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    private void readLoop() {
        try {
            String line;
            while (connected && (line = in.readLine()) != null) {
                if (onMessage != null) {
                    onMessage.accept(line);
                }
            }
        } catch (IOException e) {
            if (connected && onError != null) {
                onError.accept("Connection lost: " + e.getMessage());
            }
        } finally {
            connected = false;
            if (onDisconnected != null) {
                onDisconnected.accept("Disconnected from server");
            }
        }
    }

    public void sendRaw(String line) {
        if (out != null && connected) {
            out.println(line);
        }
    }

    public void login(String username, String password) {
        sendRaw(ChatProtocol.auth(username, password));
    }

    public void register(String username, String password) {
        sendRaw(ChatProtocol.register(username, password));
    }

    public void sendMessage(String message) {
        sendRaw(ChatProtocol.chat(message));
    }

    public void logout() {
        sendRaw(ChatProtocol.logout());
        disconnect();
    }

    public void disconnect() {
        connected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public void setOnMessage(Consumer<String> onMessage) {
        this.onMessage = onMessage;
    }

    public void setOnDisconnected(Consumer<String> onDisconnected) {
        this.onDisconnected = onDisconnected;
    }

    public void setOnError(Consumer<String> onError) {
        this.onError = onError;
    }
}
