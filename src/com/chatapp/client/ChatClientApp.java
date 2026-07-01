package com.chatapp.client;

import com.chatapp.server.ChatServer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Launches the Swing chat client.
 * Shows a connection screen so users can enter any server IP (LAN or public).
 */
public class ChatClientApp {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        boolean showAudit = false;
        String host = null;
        int port = ChatServer.DEFAULT_PORT;

        for (String arg : args) {
            if ("audit".equalsIgnoreCase(arg)) {
                showAudit = true;
            }
        }
        if (args.length >= 2 && !"audit".equalsIgnoreCase(args[0])) {
            host = args[0];
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(null, "Invalid port: " + args[1]);
                return;
            }
        }

        if (showAudit) {
            AuditLogFrame.showViewer();
        }

        if (host != null) {
            connectDirect(host, port);
            return;
        }

        SwingUtilities.invokeLater(() -> new ConnectionFrame((h, p) -> {}).setVisible(true));
    }

    private static void connectDirect(String host, int port) {
        ChatClient client = new ChatClient(host, port);
        try {
            client.connect();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                    "Cannot connect to " + host + ":" + port + "\n" + e.getMessage(),
                    "Connection Failed",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            LoginFrame loginFrame = new LoginFrame(client, username -> {
                ChatFrame chatFrame = new ChatFrame(client, username);
                chatFrame.setVisible(true);
            });
            loginFrame.setVisible(true);
        });
    }
}
