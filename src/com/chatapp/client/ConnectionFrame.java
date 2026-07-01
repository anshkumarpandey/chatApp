package com.chatapp.client;

import com.chatapp.server.ChatServer;
import com.chatapp.util.NetworkUtils;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.BiConsumer;

/**
 * First screen for remote clients: enter the host machine's IP (or hostname) and port.
 */
public class ConnectionFrame extends JFrame {

    private final BiConsumer<String, Integer> onConnected;
    private JTextField hostField;
    private JTextField portField;
    private JButton connectButton;
    private JLabel statusLabel;

    public ConnectionFrame(BiConsumer<String, Integer> onConnected) {
        this.onConnected = onConnected;

        setTitle("Chat Application - Connect to Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 280);
        setLocationRelativeTo(null);

        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(new EmptyBorder(16, 16, 16, 16));

        JLabel intro = new JLabel(
                "<html>Enter the <b>server IP address</b> shared by the person running the chat server.<br>"
                        + "Use their public IP for other networks, or LAN IP on the same Wi-Fi.</html>");
        main.add(intro, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new TitledBorder("Server Address"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        form.add(new JLabel("Server IP / Host:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        hostField = new JTextField("localhost", 24);
        form.add(hostField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        form.add(new JLabel("Port:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        portField = new JTextField(String.valueOf(ChatServer.DEFAULT_PORT), 8);
        form.add(portField, gbc);

        main.add(form, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(8, 8));
        statusLabel = new JLabel(" ");
        connectButton = new JButton("Connect");
        connectButton.addActionListener(e -> attemptConnect());

        JPanel buttonRow = new JPanel();
        buttonRow.add(connectButton);
        south.add(statusLabel, BorderLayout.NORTH);
        south.add(buttonRow, BorderLayout.SOUTH);
        main.add(south, BorderLayout.SOUTH);

        add(main);
        getRootPane().setDefaultButton(connectButton);
    }

    private void attemptConnect() {
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter the server IP or hostname.", "Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("out of range");
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Enter a valid port (1-65535).", "Invalid Port", JOptionPane.WARNING_MESSAGE);
            return;
        }

        connectButton.setEnabled(false);
        statusLabel.setText("Connecting to " + NetworkUtils.formatClientAddress(host, port) + "...");

        new Thread(() -> {
            ChatClient client = new ChatClient(host, port);
            try {
                client.connect();
                SwingUtilities.invokeLater(() -> {
                    dispose();
                    onConnected.accept(host, port);
                    LoginFrame loginFrame = new LoginFrame(client, username -> {
                        ChatFrame chatFrame = new ChatFrame(client, username);
                        chatFrame.setVisible(true);
                    });
                    loginFrame.setVisible(true);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    connectButton.setEnabled(true);
                    statusLabel.setText("Connection failed.");
                    JOptionPane.showMessageDialog(ConnectionFrame.this,
                            "Cannot reach server at " + NetworkUtils.formatClientAddress(host, port)
                                    + "\n\n" + e.getMessage()
                                    + "\n\nCheck:\n"
                                    + "- Server is running\n"
                                    + "- IP and port are correct\n"
                                    + "- Port forwarding + firewall (for other networks)",
                            "Connection Failed",
                            JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "client-connect").start();
    }
}
