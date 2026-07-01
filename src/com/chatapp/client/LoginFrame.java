package com.chatapp.client;

import com.chatapp.protocol.ChatProtocol;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.Consumer;

/**
 * Swing login and registration screen with password fields.
 */
public class LoginFrame extends JFrame {

    private final ChatClient chatClient;
    private final Consumer<String> onLoginSuccess;

    private JTextField loginUserField;
    private JPasswordField loginPasswordField;
    private JTextField registerUserField;
    private JPasswordField registerPasswordField;
    private JPasswordField registerConfirmField;
    private JButton loginButton;
    private JButton registerButton;

    public LoginFrame(ChatClient chatClient, Consumer<String> onLoginSuccess) {
        this.chatClient = chatClient;
        this.onLoginSuccess = onLoginSuccess;

        setTitle("Chat Application - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(420, 320);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Login", buildLoginPanel());
        tabs.addTab("Register", buildRegisterPanel());
        add(tabs, BorderLayout.CENTER);

        chatClient.setOnMessage(this::handleServerMessage);
        chatClient.setOnError(msg -> SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(this, msg, "Connection Error", JOptionPane.ERROR_MESSAGE)));
    }

    private JPanel buildLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(16, 16, 16, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;

        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        loginUserField = new JTextField(20);
        panel.add(loginUserField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        loginPasswordField = new JPasswordField(20);
        panel.add(loginPasswordField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        loginButton = new JButton("Login");
        loginButton.addActionListener(e -> attemptLogin());
        panel.add(loginButton, gbc);

        return panel;
    }

    private JPanel buildRegisterPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(16, 16, 16, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;

        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        registerUserField = new JTextField(20);
        panel.add(registerUserField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        registerPasswordField = new JPasswordField(20);
        panel.add(registerPasswordField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        panel.add(new JLabel("Confirm:"), gbc);
        gbc.gridx = 1;
        registerConfirmField = new JPasswordField(20);
        panel.add(registerConfirmField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        registerButton = new JButton("Create Account");
        registerButton.addActionListener(e -> attemptRegister());
        panel.add(registerButton, gbc);

        return panel;
    }

    private void attemptLogin() {
        String username = loginUserField.getText().trim();
        String password = new String(loginPasswordField.getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter username and password", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        setButtonsEnabled(false);
        chatClient.login(username, password);
    }

    private void attemptRegister() {
        String username = registerUserField.getText().trim();
        String password = new String(registerPasswordField.getPassword());
        String confirm = new String(registerConfirmField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter username and password", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Passwords do not match", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (password.length() < 6) {
            JOptionPane.showMessageDialog(this, "Password must be at least 6 characters", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setButtonsEnabled(false);
        chatClient.register(username, password);
    }

    private void handleServerMessage(String line) {
        String[] parts = ChatProtocol.parse(line);
        String command = ChatProtocol.command(parts).toUpperCase();

        SwingUtilities.invokeLater(() -> {
            switch (command) {
                case "AUTH_OK", "REGISTER_OK" -> {
                    String user = parts.length > 2 ? ChatProtocol.unescape(parts[2]) : loginUserField.getText().trim();
                    dispose();
                    onLoginSuccess.accept(user);
                }
                case "AUTH_FAIL" -> {
                    setButtonsEnabled(true);
                    String reason = parts.length > 1 ? ChatProtocol.unescape(parts[1]) : "Login failed";
                    JOptionPane.showMessageDialog(this, reason, "Login Failed", JOptionPane.ERROR_MESSAGE);
                }
                case "REGISTER_FAIL" -> {
                    setButtonsEnabled(true);
                    String reason = parts.length > 1 ? ChatProtocol.unescape(parts[1]) : "Registration failed";
                    JOptionPane.showMessageDialog(this, reason, "Registration Failed", JOptionPane.ERROR_MESSAGE);
                }
                case "ERROR" -> {
                    setButtonsEnabled(true);
                    String reason = parts.length > 1 ? ChatProtocol.unescape(parts[1]) : "Error";
                    JOptionPane.showMessageDialog(this, reason, "Error", JOptionPane.ERROR_MESSAGE);
                }
                default -> {
                }
            }
        });
    }

    private void setButtonsEnabled(boolean enabled) {
        loginButton.setEnabled(enabled);
        registerButton.setEnabled(enabled);
    }
}
