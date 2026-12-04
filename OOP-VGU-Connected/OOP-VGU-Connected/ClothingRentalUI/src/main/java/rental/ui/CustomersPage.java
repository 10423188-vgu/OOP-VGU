package rental.ui;

import rental.api.Models;

import javax.swing.*;
import java.awt.*;

final class CustomersPage extends Ui.Page {
    private final RentalDesk desk;
    private final JLabel profileId = Ui.label("—", 14, true, Ui.INK);
    private final JLabel profileName = Ui.label("Not signed in", 16, true, Ui.INK);
    private final JLabel profileEmail = Ui.label("—", 14, false, Ui.MUTED);
    private final JLabel profilePhone = Ui.label("—", 14, false, Ui.INK);
    private final JLabel profileAddress = Ui.label("—", 14, false, Ui.INK);
    private final JLabel profileRole = Ui.label("GUEST", 14, true, Ui.GREEN);
    private final JButton switchBtn = Ui.button("Sign in / Switch account", "account.switch", Ui.Style.PRIMARY);
    private final JButton logoutBtn = Ui.button("Sign out", "account.logout", Ui.Style.SECONDARY);
    private final JButton goCheckoutBtn = Ui.button("Go to New rental", "account.checkout", Ui.Style.SECONDARY);

    private final JTextField regName = Ui.input("customers.name");
    private final JTextField regEmail = Ui.input("customers.email");
    private final JPasswordField regPass = Ui.passwordInput("customers.password");
    private final JTextField regPhone = Ui.input("customers.phone");
    private final JTextField regAddress = Ui.input("customers.address");
    private final JCheckBox autoLogin = new JCheckBox("Sign in as this customer right away", true);
    private final JButton save = Ui.button("Register customer", "customers.save", Ui.Style.PRIMARY);

    CustomersPage(RentalDesk desk) {
        super("Account & Customers", "Sign in to place orders (CUSTOMER) or manage rentals (ADMIN).");
        this.desk = desk;

        JPanel info = Ui.stack();
        info.add(Ui.title("Current session", 22, Ui.INK));
        info.add(Box.createVerticalStrut(14));
        info.add(Ui.metric("User ID", profileId));
        info.add(Box.createVerticalStrut(10));
        info.add(Ui.metric("Full name", profileName));
        info.add(Box.createVerticalStrut(10));
        info.add(Ui.metric("Email", profileEmail));
        info.add(Box.createVerticalStrut(10));
        info.add(Ui.metric("Phone", profilePhone));
        info.add(Box.createVerticalStrut(10));
        info.add(Ui.metric("Address", profileAddress));
        info.add(Box.createVerticalStrut(10));
        info.add(Ui.metric("Role", profileRole));
        info.add(Box.createVerticalStrut(18));

        JTextArea note = Ui.note(3);
        note.setText("Backend rules: CUSTOMER accounts create rental orders for themselves. "
                + "ADMIN accounts confirm orders, record payments, and record returns.");
        info.add(note);
        main.add(info, BorderLayout.NORTH);
        main.add(Ui.actions(switchBtn, goCheckoutBtn, logoutBtn), BorderLayout.SOUTH);

        side.add(Ui.title("Register customer", 23, Ui.INK), BorderLayout.NORTH);
        JPanel form = Ui.stack();
        form.add(Ui.field("Full name", regName));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Email", regEmail));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Password (min 8 chars)", regPass));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Phone", regPhone));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Address", regAddress));
        form.add(Box.createVerticalStrut(10));
        autoLogin.setOpaque(false);
        autoLogin.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(autoLogin);
        form.add(Box.createVerticalStrut(14));
        save.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(save);
        side.add(form);

        switchBtn.addActionListener(e -> desk.openLogin());
        goCheckoutBtn.addActionListener(e -> desk.open(RentalDesk.Screen.CHECKOUT));
        logoutBtn.addActionListener(e -> desk.runAsync("Signing out...", () -> {
            desk.session.api.logout();
            return null;
        }, ignored -> {
            desk.updateAccountBadge();
            refresh();
            desk.message("Signed out.", false);
        }));
        save.addActionListener(e -> registerCustomer());
    }

    private void registerCustomer() {
        String name = regName.getText().strip();
        String email = regEmail.getText().strip();
        String pass = new String(regPass.getPassword());
        String phone = regPhone.getText().strip();
        String address = regAddress.getText().strip();
        if (name.isEmpty() || email.isEmpty() || pass.length() < 8) {
            desk.message("Enter full name, email, and password (min 8 characters).", true);
            return;
        }
        boolean signInAfter = autoLogin.isSelected();
        desk.runAsync("Registering customer...", () -> {
            Models.User created = desk.session.api.register(name, email, pass, phone, address);
            if (signInAfter) {
                desk.session.api.login(email, pass);
            }
            return created;
        }, user -> {
            regName.setText("");
            regEmail.setText("");
            regPass.setText("");
            regPhone.setText("");
            regAddress.setText("");
            desk.updateAccountBadge();
            refresh();
            desk.message(signInAfter
                    ? "Registered and signed in as " + user.fullName() + " (#" + user.id() + ")."
                    : "Registered customer " + user.fullName() + " (#" + user.id() + ").", false);
        });
    }

    @Override void refresh() {
        Models.User user = desk.session.api.currentUser();
        if (user == null) {
            profileId.setText("—");
            profileName.setText("Not signed in");
            profileEmail.setText("—");
            profilePhone.setText("—");
            profileAddress.setText("—");
            profileRole.setText("GUEST");
            profileRole.setForeground(Ui.MUTED);
            logoutBtn.setEnabled(false);
            goCheckoutBtn.setEnabled(false);
            summary.setText("Guest mode");
        } else {
            profileId.setText("#" + user.id());
            profileName.setText(user.fullName());
            profileEmail.setText(user.email());
            profilePhone.setText(user.phone() == null || user.phone().isBlank() ? "—" : user.phone());
            profileAddress.setText(user.address() == null || user.address().isBlank() ? "—" : user.address());
            profileRole.setText(user.role());
            profileRole.setForeground(user.isAdmin() ? Ui.AMBER : Ui.GREEN);
            logoutBtn.setEnabled(true);
            goCheckoutBtn.setEnabled(user.isCustomer());
            summary.setText("Signed in: " + user.role());
        }
    }
}
