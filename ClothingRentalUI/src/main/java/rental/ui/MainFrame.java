package rental.ui;

import rental.controller.ApiException;
import rental.controller.RentalController;
import rental.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;

public class MainFrame extends JFrame {
    private RentalController controller;

    private JLabel serverStatusLabel;
    private JLabel userStatusLabel;
    private JButton authButton;

    private CatalogPanel catalogPanel;
    private CheckoutPanel checkoutPanel;
    private LedgerPanel ledgerPanel;
    private AccountPanel accountPanel;

    public MainFrame(RentalController controller) {
        this.controller = controller;

        setTitle("Clothing Rental System");
        setSize(980, 660);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        add(createHeaderPanel(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        catalogPanel = new CatalogPanel(controller, this);
        checkoutPanel = new CheckoutPanel(controller, this);
        ledgerPanel = new LedgerPanel(controller, this);
        accountPanel = new AccountPanel(controller, this);

        tabs.addTab("Catalog", catalogPanel);
        tabs.addTab("Checkout", checkoutPanel);
        tabs.addTab("Orders & Ledger", ledgerPanel);
        tabs.addTab("Account", accountPanel);

        add(tabs, BorderLayout.CENTER);

        refreshAll();
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        header.setBackground(new Color(240, 243, 247));

        JLabel titleLabel = new JLabel("Clothing Rental Store");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        header.add(titleLabel, BorderLayout.WEST);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightPanel.setOpaque(false);

        serverStatusLabel = new JLabel("Server: Checking...");
        userStatusLabel = new JLabel("Not logged in");
        authButton = new JButton("Login / Register");
        authButton.addActionListener(e -> {
            if (controller.isLoggedIn()) {
                controller.logout();
                refreshAll();
            } else {
                openLoginDialog();
            }
        });

        rightPanel.add(serverStatusLabel);
        rightPanel.add(userStatusLabel);
        rightPanel.add(authButton);
        header.add(rightPanel, BorderLayout.EAST);

        return header;
    }

    public void openLoginDialog() {
        LoginDialog dialog = new LoginDialog(this, controller);
        dialog.setVisible(true);
        if (dialog.isSucceeded()) {
            refreshAll();
        }
    }

    public void refreshAll() {
        boolean online = controller.checkServerConnection();
        if (online) {
            serverStatusLabel.setText("Server: Connected");
            serverStatusLabel.setForeground(new Color(0, 128, 0));
            try {
                controller.refreshCatalog();
                if (controller.isLoggedIn()) {
                    controller.refreshOrders();
                }
            } catch (ApiException ex) {
                JOptionPane.showMessageDialog(this, "Failed to load data: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        } else {
            serverStatusLabel.setText("Server: Offline");
            serverStatusLabel.setForeground(Color.RED);
        }

        refreshTabsOnly();
    }

    public void refreshTabsOnly() {
        User user = controller.getCurrentUser();
        if (user == null) {
            userStatusLabel.setText("Not logged in");
            authButton.setText("Login / Register");
        } else {
            userStatusLabel.setText(user.getFullName() + " (" + user.getRole() + ")");
            authButton.setText("Logout");
        }

        catalogPanel.reloadData();
        checkoutPanel.reloadData();
        ledgerPanel.reloadData();
        accountPanel.reloadData();
    }
}
