package rental.ui;

import rental.controller.RentalController;
import rental.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class AccountPanel extends JPanel {
    private RentalController controller;
    private MainFrame mainFrame;

    private JLabel nameLabel;
    private JLabel emailLabel;
    private JLabel phoneLabel;
    private JLabel addressLabel;
    private JLabel roleLabel;
    private JLabel serverLabel;

    public AccountPanel(RentalController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel infoPanel = new JPanel(new GridLayout(6, 2, 10, 12));
        infoPanel.setBorder(BorderFactory.createTitledBorder("Account Information"));

        infoPanel.add(new JLabel("Full Name:"));
        nameLabel = new JLabel("-");
        infoPanel.add(nameLabel);

        infoPanel.add(new JLabel("Email:"));
        emailLabel = new JLabel("-");
        infoPanel.add(emailLabel);

        infoPanel.add(new JLabel("Phone:"));
        phoneLabel = new JLabel("-");
        infoPanel.add(phoneLabel);

        infoPanel.add(new JLabel("Address:"));
        addressLabel = new JLabel("-");
        infoPanel.add(addressLabel);

        infoPanel.add(new JLabel("Role:"));
        roleLabel = new JLabel("-");
        infoPanel.add(roleLabel);

        infoPanel.add(new JLabel("Backend URL:"));
        serverLabel = new JLabel(controller.getBaseUrl());
        infoPanel.add(serverLabel);

        add(infoPanel, BorderLayout.NORTH);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        JButton loginBtn = new JButton("Login / Register");
        loginBtn.addActionListener(e -> mainFrame.openLoginDialog());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.addActionListener(e -> {
            controller.logout();
            mainFrame.refreshAll();
        });

        JButton urlBtn = new JButton("Change Backend URL");
        urlBtn.addActionListener(e -> {
            String newUrl = JOptionPane.showInputDialog(this, "Enter Backend URL:", controller.getBaseUrl());
            if (newUrl != null && !newUrl.trim().isEmpty()) {
                controller.setBaseUrl(newUrl.trim());
                mainFrame.refreshAll();
            }
        });

        btnPanel.add(loginBtn);
        btnPanel.add(logoutBtn);
        btnPanel.add(urlBtn);
        add(btnPanel, BorderLayout.CENTER);
    }

    public void reloadData() {
        serverLabel.setText(controller.getBaseUrl());
        User user = controller.getCurrentUser();
        if (user == null) {
            nameLabel.setText("Not logged in");
            emailLabel.setText("-");
            phoneLabel.setText("-");
            addressLabel.setText("-");
            roleLabel.setText("-");
        } else {
            nameLabel.setText(user.getFullName());
            emailLabel.setText(user.getEmail());
            phoneLabel.setText(user.getPhone() == null ? "-" : user.getPhone());
            addressLabel.setText(user.getAddress() == null ? "-" : user.getAddress());
            roleLabel.setText(user.getRole());
        }
    }
}
