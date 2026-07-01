package com.chatapp.server;

import com.chatapp.util.NetworkUtils;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;

/**
 * Shows the addresses remote users should enter to connect to this server.
 */
public class ServerInfoFrame extends JFrame {

    private final int port;
    private final JTextArea addressArea;
    private final JLabel statusLabel;

    public ServerInfoFrame(int port) {
        this.port = port;

        setTitle("Chat Server - Running");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(560, 520);
        setLocationRelativeTo(null);

        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(new EmptyBorder(12, 12, 12, 12));

        statusLabel = new JLabel("Server is listening on port " + port + " (all networks)");
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));
        main.add(statusLabel, BorderLayout.NORTH);

        addressArea = new JTextArea();
        addressArea.setEditable(false);
        addressArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        addressArea.setText(buildAddressText(null));
        main.add(new JScrollPane(addressArea), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new GridLayout(1, 2, 8, 0));
        JButton refreshButton = new JButton("Refresh Public IP");
        refreshButton.addActionListener(e -> refreshPublicIp(refreshButton));
        JButton closeButton = new JButton("Stop Server");
        closeButton.addActionListener(e -> {
            int choice = javax.swing.JOptionPane.showConfirmDialog(this,
                    "Stop the chat server?",
                    "Confirm",
                    javax.swing.JOptionPane.YES_NO_OPTION);
            if (choice == javax.swing.JOptionPane.YES_OPTION) {
                System.exit(0);
            }
        });
        bottom.add(refreshButton);
        bottom.add(closeButton);

        JPanel hintPanel = new JPanel(new BorderLayout());
        hintPanel.setBorder(new TitledBorder("Share with others"));
        hintPanel.add(new JLabel(
                "<html>Anyone on another PC/network opens the <b>client</b> app and enters one of the addresses below.</html>"),
                BorderLayout.NORTH);
        hintPanel.add(bottom, BorderLayout.SOUTH);

        main.add(hintPanel, BorderLayout.SOUTH);
        add(main);

        new Thread(this::loadPublicIpAsync, "public-ip-lookup").start();
    }

    private String buildAddressText(String publicIp) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== SAME NETWORK (LAN / Wi-Fi) ===\n");
        sb.append("Friends on your Wi-Fi use one of these (no router setup):\n");
        for (String ip : NetworkUtils.getLocalIpv4Addresses()) {
            sb.append("  ").append(NetworkUtils.formatClientAddress(ip, port)).append("\n");
        }
        sb.append("\n=== OTHER NETWORKS (Internet / mobile data) ===\n");
        if (publicIp != null) {
            sb.append("Share this with remote friends:\n");
            sb.append("  ").append(NetworkUtils.formatClientAddress(publicIp, port)).append("\n\n");
        } else {
            sb.append("  Detecting public IP... (or use https://whatismyip.com)\n\n");
        }
        sb.append(NetworkUtils.buildSetupGuide(port));
        return sb.toString();
    }

    private void loadPublicIpAsync() {
        String publicIp = NetworkUtils.getPublicIp();
        SwingUtilities.invokeLater(() -> addressArea.setText(buildAddressText(publicIp)));
    }

    private void refreshPublicIp(JButton button) {
        button.setEnabled(false);
        new Thread(() -> {
            String publicIp = NetworkUtils.getPublicIp();
            SwingUtilities.invokeLater(() -> {
                addressArea.setText(buildAddressText(publicIp));
                button.setEnabled(true);
            });
        }, "public-ip-refresh").start();
    }
}
