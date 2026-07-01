package com.chatapp.db;

import com.chatapp.dao.AuditDAO;
import com.chatapp.dao.UserDAO;
import com.chatapp.model.User;

/**
 * One-time database bootstrap: creates schema and optional demo user.
 */
public final class DatabaseSetup {

    private DatabaseSetup() {
    }

    public static void main(String[] args) throws Exception {
        String demoUser = args.length > 0 ? args[0] : "admin";
        String demoPass = args.length > 1 ? args[1] : "admin123";

        DatabaseManager.initializeSchema();
        UserDAO userDAO = new UserDAO();
        AuditDAO auditDAO = new AuditDAO();

        if (userDAO.findByUsername(demoUser).isEmpty()) {
            User user = userDAO.register(demoUser, demoPass);
            auditDAO.log(AuditDAO.USER_REGISTER, user.getId(), user.getUsername(), "127.0.0.1",
                    "Demo user created by DatabaseSetup");
            System.out.println("Created demo user: " + demoUser);
        } else {
            System.out.println("User already exists: " + demoUser);
        }

        System.out.println("Database ready. Connection OK: " + DatabaseManager.testConnection());
    }
}
