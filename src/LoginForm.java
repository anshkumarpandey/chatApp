import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class LoginForm extends JFrame {

    private JLabel usernameLabel, passwordLabel, cityLabel, resultLabel;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JComboBox<String> cityCombo;
    private JButton submitButton;

    public LoginForm() {

        setTitle("User Registration Form");
        setSize(400, 300);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new GridLayout(5, 2, 10, 10));

        // Labels
        usernameLabel = new JLabel("Username:");
        passwordLabel = new JLabel("Password:");
        cityLabel = new JLabel("City:");

        // Input Fields
        usernameField = new JTextField();
        passwordField = new JPasswordField();

        // City Dropdown
        String[] cities = {"Select City", "Delhi", "Mumbai", "Kolkata", "Bangalore", "Chennai"};
        cityCombo = new JComboBox<>(cities);

        // Button
        submitButton = new JButton("Submit");

        // Result Label
        resultLabel = new JLabel("");

        // Add Components
        add(usernameLabel);
        add(usernameField);

        add(passwordLabel);
        add(passwordField);

        add(cityLabel);
        add(cityCombo);

        add(submitButton);
        add(resultLabel);

        // Empty Label for spacing
        add(new JLabel());

        // Action Listener
        submitButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {

                String username = usernameField.getText();
                String password = new String(passwordField.getPassword());
                String city = (String) cityCombo.getSelectedItem();

                resultLabel.setText("Welcome " + username);

                JOptionPane.showMessageDialog(
                        null,
                        "Username: " + username +
                                "\nPassword: " + password +
                                "\nCity: " + city
                );
            }
        });

        setLocationRelativeTo(null); // Center the window
        setVisible(true);
    }

    public static void main(String[] args) {
        new LoginForm();
    }
}