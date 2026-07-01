package com.chatapp.client;

import com.chatapp.protocol.ChatProtocol;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Main chat room Swing UI.
 */
public class ChatFrame extends JFrame {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ChatClient chatClient;
    private final String username;

    private JTextArea messageArea;
    private JTextField inputField;
    private DefaultListModel<String> onlineListModel;
    private JButton sendButton;
    private JButton logoutButton;

    public ChatFrame(ChatClient chatClient, String username) {
        this.chatClient = chatClient;
        this.username = username;

        setTitle("Chat Room - " + username);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(800, 550);
        setLocationRelativeTo(null);

        messageArea = new JTextArea();
        messageArea.setEditable(false);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);

        onlineListModel = new DefaultListModel<>();
        JList<String> onlineList = new JList<>(onlineListModel);
        onlineList.setPreferredSize(new Dimension(140, 0));

        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setBorder(new TitledBorder("Online Users"));
        rightPanel.add(new JScrollPane(onlineList), BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(new EmptyBorder(8, 8, 8, 8));
        inputField = new JTextField();
        sendButton = new JButton("Send");
        logoutButton = new JButton("Logout");

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonPanel.add(sendButton);
        buttonPanel.add(logoutButton);

        bottomPanel.add(new JLabel("Message:"), BorderLayout.WEST);
        bottomPanel.add(inputField, BorderLayout.CENTER);
        bottomPanel.add(buttonPanel, BorderLayout.EAST);

        add(new JScrollPane(messageArea), BorderLayout.CENTER);
        add(rightPanel, BorderLayout.EAST);
        add(bottomPanel, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> sendCurrentMessage());
        inputField.addActionListener(e -> sendCurrentMessage());
        logoutButton.addActionListener(e -> logout());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                logout();
            }
        });

        chatClient.setOnMessage(this::handleServerMessage);
        chatClient.setOnDisconnected(msg -> SwingUtilities.invokeLater(() -> {
            appendSystem(msg);
            sendButton.setEnabled(false);
            inputField.setEnabled(false);
        }));
        chatClient.setOnError(msg -> SwingUtilities.invokeLater(() ->
                appendSystem("Error: " + msg)));

        appendSystem("Welcome, " + username + "! Messages are saved and audited.");
    }

    private void sendCurrentMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        chatClient.sendMessage(text);
        inputField.setText("");
    }

    private void logout() {
        sendButton.setEnabled(false);
        inputField.setEnabled(false);
        chatClient.logout();
        dispose();
        System.exit(0);
    }

    private void handleServerMessage(String line) {
        String[] parts = ChatProtocol.parse(line);
        String command = ChatProtocol.command(parts).toUpperCase();

        SwingUtilities.invokeLater(() -> {
            switch (command) {
                case "MSG", "HIST" -> {
                    if (parts.length >= 4) {
                        String sender = ChatProtocol.unescape(parts[1]);
                        String time = ChatProtocol.unescape(parts[2]);
                        String content = ChatProtocol.unescape(parts[3]);
                        appendChat(sender, time, content);
                    }
                }
                case "JOIN" -> {
                    if (parts.length >= 2) {
                        appendSystem(ChatProtocol.unescape(parts[1]) + " joined the chat");
                    }
                }
                case "LEAVE" -> {
                    if (parts.length >= 2) {
                        appendSystem(ChatProtocol.unescape(parts[1]) + " left the chat");
                    }
                }
                case "ONLINE" -> updateOnlineUsers(parts);
                case "ERROR" -> {
                    if (parts.length >= 2) {
                        appendSystem("Server: " + ChatProtocol.unescape(parts[1]));
                    }
                }
                default -> {
                }
            }
        });
    }

    private void updateOnlineUsers(String[] parts) {
        onlineListModel.clear();
        if (parts.length < 2) {
            return;
        }
        String list = ChatProtocol.unescape(parts[1]);
        if (list.isBlank()) {
            return;
        }
        for (String user : list.split(",")) {
            if (!user.isBlank()) {
                onlineListModel.addElement(user.trim());
            }
        }
    }

    private void appendChat(String sender, String time, String content) {
        messageArea.append("[" + formatTime(time) + "] " + sender + ": " + content + "\n");
        messageArea.setCaretPosition(messageArea.getDocument().getLength());
    }

    private void appendSystem(String text) {
        messageArea.append("*** " + text + " ***\n");
        messageArea.setCaretPosition(messageArea.getDocument().getLength());
    }

    private String formatTime(String time) {
        try {
            return LocalDateTime.parse(time, TIME_FORMAT).format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        } catch (DateTimeParseException e) {
            return time;
        }
    }
}
