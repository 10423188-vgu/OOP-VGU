package rental.ui;

import rental.api.ApiClient;
import rental.api.Models;

import javax.swing.*;
import java.awt.*;

final class LoginDialog extends JDialog {
    private final ApiClient api;
    private boolean succeeded;

    private final JTextField loginEmail = Ui.input("login.email");
    private final JPasswordField loginPass = Ui.passwordInput("login.password");
    private final JTextField regName = Ui.input("reg.name");
    private final JTextField regEmail = Ui.input("reg.email");
    private final JPasswordField regPass = Ui.passwordInput("reg.password");
    private final JTextField regPhone = Ui.input("reg.phone");
    private final JTextField regAddress = Ui.input("reg.address");
    private final JLabel status = Ui.label(" ", 13, false, Ui.MUTED);
    private final JButton loginBtn = Ui.button("Sign in", "login.submit", Ui.Style.PRIMARY);
    private final JButton regBtn = Ui.button("Create account & sign in", "reg.submit", Ui.Style.PRIMARY);

    LoginDialog(Window owner, ApiClient api) {
        super(owner, "Sign in to Clothing Rental", ModalityType.APPLICATION_MODAL);
        this.api = api;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Ui.PAPER);
        root.setBorder(Ui.pad(18, 22, 18, 22));

        JPanel head = Ui.panel(new BorderLayout(0, 4));
        head.add(Ui.title("Account sign in", 24, Ui.INK), BorderLayout.NORTH);
        head.add(Ui.label("Backend: " + api.baseUrl(), 12, false, Ui.MUTED), BorderLayout.SOUTH);
        root.add(head, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Ui.font(13, true));
        tabs.addTab("Sign in", buildLoginTab());
        tabs.addTab("Register Customer", buildRegisterTab());
        root.add(tabs, BorderLayout.CENTER);

        JPanel foot = Ui.panel(new BorderLayout(0, 6));
        foot.add(status, BorderLayout.NORTH);
        JButton close = Ui.button("Continue as guest (browse only)", "login.guest", Ui.Style.SECONDARY);
        close.addActionListener(e -> dispose());
        foot.add(close, BorderLayout.SOUTH);
        root.add(foot, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setMinimumSize(new Dimension(430, 430));
        setLocationRelativeTo(owner);
        checkHealth();
    }

    private JPanel buildLoginTab() {
        JPanel card = Ui.card();
        JPanel form = Ui.stack();
        form.add(Ui.field("Email", loginEmail));
        form.add(Box.createVerticalStrut(12));
        form.add(Ui.field("Password", loginPass));
        form.add(Box.createVerticalStrut(16));
        loginBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(loginBtn);
        card.add(form, BorderLayout.NORTH);

        loginBtn.addActionListener(e -> doLogin());
        loginPass.addActionListener(e -> doLogin());
        return card;
    }

    private JPanel buildRegisterTab() {
        JPanel card = Ui.card();
        JPanel form = Ui.stack();
        form.add(Ui.field("Full name", regName));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Email", regEmail));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Password (min 8 chars)", regPass));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Phone (optional)", regPhone));
        form.add(Box.createVerticalStrut(9));
        form.add(Ui.field("Address (optional)", regAddress));
        form.add(Box.createVerticalStrut(14));
        regBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(regBtn);
        card.add(form, BorderLayout.NORTH);

        regBtn.addActionListener(e -> doRegister());
        return card;
    }

    private void checkHealth() {
        new SwingWorker<Boolean, Void>() {
            @Override protected Boolean doInBackground() { return api.isHealthy(); }
            @Override protected void done() {
                try {
                    if (get()) {
                        status.setText("API server online.");
                        status.setForeground(Ui.GREEN);
                    } else {
                        status.setText("API server offline. Run dev.ps1 first.");
                        status.setForeground(Ui.RUST);
                    }
                } catch (Exception ignored) { }
            }
        }.execute();
    }

    private void doLogin() {
        String email = loginEmail.getText().strip();
        String pass = new String(loginPass.getPassword());
        if (email.isEmpty() || pass.isEmpty()) {
            setError("Enter both email and password.");
            return;
        }
        setBusy(true, "Signing in...");
        new SwingWorker<Models.AuthTokens, Void>() {
            @Override protected Models.AuthTokens doInBackground() {
                return api.login(email, pass);
            }
            @Override protected void done() {
                setBusy(false, null);
                try {
                    get();
                    succeeded = true;
                    dispose();
                } catch (Exception ex) {
                    setError(unwrap(ex));
                }
            }
        }.execute();
    }

    private void doRegister() {
        String fullName = regName.getText().strip();
        String email = regEmail.getText().strip();
        String pass = new String(regPass.getPassword());
        if (fullName.isEmpty() || email.isEmpty() || pass.length() < 8) {
            setError("Enter full name, valid email, and password (at least 8 characters).");
            return;
        }
        setBusy(true, "Creating account...");
        new SwingWorker<Models.AuthTokens, Void>() {
            @Override protected Models.AuthTokens doInBackground() {
                api.register(fullName, email, pass, regPhone.getText(), regAddress.getText());
                return api.login(email, pass);
            }
            @Override protected void done() {
                setBusy(false, null);
                try {
                    get();
                    succeeded = true;
                    dispose();
                } catch (Exception ex) {
                    setError(unwrap(ex));
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy, String msg) {
        loginBtn.setEnabled(!busy);
        regBtn.setEnabled(!busy);
        if (msg != null) {
            status.setForeground(Ui.MUTED);
            status.setText(msg);
        }
    }

    private void setError(String msg) {
        status.setForeground(Ui.RUST);
        status.setText(msg);
    }

    private static String unwrap(Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return cause.getMessage() != null ? cause.getMessage() : "Unexpected error";
    }

    static boolean showDialog(Component parent, ApiClient api) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        LoginDialog dialog = new LoginDialog(owner, api);
        dialog.setVisible(true);
        return dialog.succeeded;
    }
}
