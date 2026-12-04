package rental.ui;

import rental.controller.ApiException;
import rental.controller.RentalController;
import rental.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class LoginDialog extends JDialog {
    private RentalController controller;
    private boolean succeeded;

    private JTextField loginEmailField;
    private JPasswordField loginPasswordField;

    private JTextField regNameField;
    private JTextField regEmailField;
    private JPasswordField regPasswordField;
    private JTextField regPhoneField;
    private JTextField regAddressField;

    public LoginDialog(JFrame parent, RentalController controller) {
        super(parent, "Login / Register", true);
        this.controller = controller;
        this.succeeded = false;

        setSize(420, 340);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Login", createLoginPanel());
        tabs.addTab("Register", createRegisterPanel());
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel form = new JPanel(new GridLayout(2, 2, 8, 12));
        form.add(new JLabel("Email:"));
        loginEmailField = new JTextField();
        form.add(loginEmailField);

        form.add(new JLabel("Password:"));
        loginPasswordField = new JPasswordField();
        form.add(loginPasswordField);

        panel.add(form, BorderLayout.NORTH);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton loginBtn = new JButton("Login");
        JButton cancelBtn = new JButton("Cancel");

        loginBtn.addActionListener(e -> doLogin());
        cancelBtn.addActionListener(e -> dispose());

        btnPanel.add(cancelBtn);
        btnPanel.add(loginBtn);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createRegisterPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 15, 12, 15));

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("Full Name (*):"));
        regNameField = new JTextField();
        form.add(regNameField);

        form.add(new JLabel("Email (*):"));
        regEmailField = new JTextField();
        form.add(regEmailField);

        form.add(new JLabel("Password (*):"));
        regPasswordField = new JPasswordField();
        form.add(regPasswordField);

        form.add(new JLabel("Phone:"));
        regPhoneField = new JTextField();
        form.add(regPhoneField);

        form.add(new JLabel("Address:"));
        regAddressField = new JTextField();
        form.add(regAddressField);

        panel.add(form, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton registerBtn = new JButton("Register & Login");
        JButton cancelBtn = new JButton("Cancel");

        registerBtn.addActionListener(e -> doRegister());
        cancelBtn.addActionListener(e -> dispose());

        btnPanel.add(cancelBtn);
        btnPanel.add(registerBtn);
        panel.add(btnPanel, BorderLayout.SOUTH);

        return panel;
    }

    private void doLogin() {
        String email = loginEmailField.getText().trim();
        String password = new String(loginPasswordField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter email and password.",
                    "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            User user = controller.login(email, password);
            JOptionPane.showMessageDialog(this, "Welcome, " + user.getFullName() + " (" + user.getRole() + ")");
            succeeded = true;
            dispose();
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Login failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void doRegister() {
        String name = regNameField.getText().trim();
        String email = regEmailField.getText().trim();
        String password = new String(regPasswordField.getPassword());
        String phone = regPhoneField.getText().trim();
        String address = regAddressField.getText().trim();

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Full name, email, and password are required.",
                    "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            controller.register(name, email, password, phone, address);
            User user = controller.login(email, password);
            JOptionPane.showMessageDialog(this, "Account created! Welcome, " + user.getFullName());
            succeeded = true;
            dispose();
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Registration failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean isSucceeded() {
        return succeeded;
    }
}
