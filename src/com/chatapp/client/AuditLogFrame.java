package com.chatapp.client;

import com.chatapp.dao.AuditDAO;
import com.chatapp.db.DatabaseManager;
import com.chatapp.model.AuditLog;

import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Swing viewer for database audit logs (admin/monitoring).
 */
public class AuditLogFrame extends JFrame {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public AuditLogFrame() {
        setTitle("Chat Application - Audit Logs");
        setSize(900, 500);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        String[] columns = {"ID", "Event", "User", "IP", "Details", "Time"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        try {
            if (!DatabaseManager.testConnection()) {
                model.addRow(new Object[]{"-", "ERROR", "-", "-", "Cannot connect to MySQL", "-"});
            } else {
                AuditDAO auditDAO = new AuditDAO();
                List<AuditLog> logs = auditDAO.getRecentLogs(200);
                for (AuditLog log : logs) {
                    model.addRow(new Object[]{
                            log.getId(),
                            log.getEventType(),
                            log.getUsername() != null ? log.getUsername() : "-",
                            log.getIpAddress() != null ? log.getIpAddress() : "-",
                            log.getDetails() != null ? log.getDetails() : "",
                            log.getCreatedAt() != null ? log.getCreatedAt().format(FORMAT) : "-"
                    });
                }
            }
        } catch (SQLException e) {
            model.addRow(new Object[]{"-", "ERROR", "-", "-", e.getMessage(), "-"});
        }

        add(new JScrollPane(new JTable(model)));
    }

    public static void showViewer() {
        SwingUtilities.invokeLater(() -> new AuditLogFrame().setVisible(true));
    }
}
