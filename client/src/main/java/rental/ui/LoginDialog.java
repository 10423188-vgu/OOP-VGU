package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

/** Sign-in and registration window shown before the desk opens. */
final class LoginDialog extends JDialog {
    private final ApiClient api = new ApiClient();
    private final JPanel page = new JPanel(new BorderLayout());
    private final JTextField email = Ui.input("login.email");
    private final JPasswordField password = passwordField("login.password", email);
    private final JTextArea loginMessage = message("login.error");
    private final JTextField fullName = Ui.input("register.fullName");
    private final JTextField registerEmail = Ui.input("register.email");
    private final JPasswordField registerPassword = passwordField("register.password", registerEmail);
    private final JPasswordField confirmPassword = passwordField("register.confirmPassword", registerEmail);
    private final JTextArea registerMessage = message("register.error");
    private JButton signInButton;
    private JButton registerButton;
    private JPanel loginCard;
    private JPanel registrationCard;
    private boolean signedIn;

    private LoginDialog() {
        super((Frame) null, "Clothing Rental System · Sign in", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        loginCard = signInCard();
        registrationCard = registerCard();
        page.setBackground(Ui.PAPER);
        page.setBorder(Ui.pad(18, 18, 18, 18));
        setContentPane(page);
        showCard(loginCard, "Sign in", signInButton);
        setResizable(false);
    }

    private JPanel signInCard() {
        JPanel card = card("Sign in with an approved staff account.");
        JPanel form = Ui.stack();
        form.add(Ui.field("Email", email));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("Password", password));
        form.add(Box.createVerticalStrut(8));
        form.add(loginMessage);
        form.add(Ui.label("Backend: " + api.baseUrl(), 12, false, Ui.MUTED));
        card.add(form);

        JButton signIn = Ui.button("Sign in", "login.submit", Ui.Style.PRIMARY);
        signInButton = signIn;
        JButton showRegister = Ui.button("Register", "login.showRegister", Ui.Style.SECONDARY);
        JButton quit = Ui.button("Quit", "login.quit", Ui.Style.SECONDARY);
        card.add(Ui.actions(signIn, showRegister, quit), BorderLayout.SOUTH);
        signIn.addActionListener(e -> attemptSignIn());
        showRegister.addActionListener(e -> showRegister());
        quit.addActionListener(e -> dispose());
        return card;
    }

    private JPanel registerCard() {
        JPanel card = card("Create an account to use the rental desk.");
        JPanel form = Ui.stack();
        form.add(Ui.field("Full name", fullName));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("Email", registerEmail));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("Password (8–128 characters)", registerPassword));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("Confirm password", confirmPassword));
        form.add(Box.createVerticalStrut(8));
        form.add(registerMessage);
        card.add(form);

        JButton register = Ui.button("Register", "register.submit", Ui.Style.PRIMARY);
        registerButton = register;
        JButton back = Ui.button("Back to sign in", "register.back", Ui.Style.SECONDARY);
        card.add(Ui.actions(register, back), BorderLayout.SOUTH);
        register.addActionListener(e -> attemptRegister());
        back.addActionListener(e -> showSignIn());
        return card;
    }

    private JPanel card(String subtitle) {
        JPanel card = Ui.card();
        card.setBorder(BorderFactory.createCompoundBorder(card.getBorder(), Ui.pad(8, 8, 4, 8)));
        JPanel head = Ui.panel(new BorderLayout(0, 4));
        head.add(Ui.title("Rental desk", 27, Ui.INK), BorderLayout.NORTH);
        head.add(Ui.label(subtitle, 13, false, Ui.MUTED));
        card.add(head, BorderLayout.NORTH);
        return card;
    }

    private static JPasswordField passwordField(String name, JTextField matchingInput) {
        JPasswordField field = new JPasswordField(12);
        field.setName(name);
        field.setFont(Ui.font(14, false));
        field.setBorder(matchingInput.getBorder());
        return field;
    }

    private static JTextArea message(String name) {
        JTextArea area = Ui.note(2);
        area.setName(name);
        area.setForeground(Ui.RUST);
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        return area;
    }

    private void showRegister() {
        registerEmail.setText(email.getText().strip());
        registerMessage.setText("");
        showCard(registrationCard, "Register", registerButton);
        fullName.requestFocusInWindow();
    }

    private void showSignIn() {
        loginMessage.setText("");
        showCard(loginCard, "Sign in", signInButton);
        email.requestFocusInWindow();
    }

    private void showCard(JPanel card, String title, JButton defaultButton) {
        page.removeAll();
        page.add(card);
        setTitle("Clothing Rental System · " + title);
        getRootPane().setDefaultButton(defaultButton);
        pack();
        setSize(Math.max(getWidth(), 500), getHeight());
        setLocationRelativeTo(null);
        page.revalidate();
        page.repaint();
    }

    private void attemptSignIn() {
        char[] secret = password.getPassword();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            if (email.getText().isBlank() || secret.length == 0) {
                loginMessage.setForeground(Ui.RUST);
                loginMessage.setText("Enter your email and password.");
                return;
            }
            api.login(email.getText(), secret);
            signedIn = true;
            dispose();
        } catch (ApiClient.ApiException | IllegalStateException ex) {
            loginMessage.setForeground(Ui.RUST);
            loginMessage.setText(ex.getMessage());
            password.selectAll();
            password.requestFocusInWindow();
        } finally {
            Arrays.fill(secret, '\0');
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void attemptRegister() {
        char[] secret = registerPassword.getPassword();
        char[] confirmation = confirmPassword.getPassword();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            if (fullName.getText().isBlank() || registerEmail.getText().isBlank()) {
                registerMessage.setText("Enter your full name and email.");
            } else if (secret.length < 8 || secret.length > 128) {
                registerMessage.setText("Password must contain 8 to 128 characters.");
            } else if (!Arrays.equals(secret, confirmation)) {
                registerMessage.setText("Passwords do not match.");
            } else {
                String role = api.register(fullName.getText(), registerEmail.getText(), secret);
                email.setText(registerEmail.getText().strip());
                password.setText("");
                registerPassword.setText("");
                confirmPassword.setText("");
                showSignIn();
                loginMessage.setForeground(Ui.GREEN);
                loginMessage.setText("ADMIN".equals(role)
                        ? "Administrator account created. Sign in to continue."
                        : "Staff account created. Ask an administrator to approve it before signing in.");
            }
        } catch (ApiClient.ApiException ex) {
            registerMessage.setText(ex.getMessage());
        } finally {
            Arrays.fill(secret, '\0');
            Arrays.fill(confirmation, '\0');
            setCursor(Cursor.getDefaultCursor());
        }
    }

    /** Blocks until staff sign in (returns the connected client) or quit (returns null). */
    static ApiClient signIn() {
        LoginDialog dialog = new LoginDialog();
        dialog.setVisible(true);
        return dialog.signedIn ? dialog.api : null;
    }
}
