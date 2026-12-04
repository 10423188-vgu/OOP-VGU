package rental.ui;

import rental.controller.ApiException;
import rental.controller.RentalController;
import rental.model.CartItem;
import rental.model.RentalOrder;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;

public class CheckoutPanel extends JPanel {
    private RentalController controller;
    private MainFrame mainFrame;

    private DefaultTableModel cartModel;
    private JTable cartTable;
    private JLabel totalLabel;
    private JTextField rentalDateField;
    private JTextField returnDateField;
    private JTextField discountField;

    public CheckoutPanel(RentalController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        String[] cols = {"ID", "Item Name", "Size", "Unit Price ($)", "Qty", "Subtotal ($)"};
        cartModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(cartModel);
        cartTable.setRowHeight(24);
        add(new JScrollPane(cartTable), BorderLayout.CENTER);

        add(createBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel createBottomPanel() {
        JPanel container = new JPanel(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(2, 4, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder("Rental Details"));

        form.add(new JLabel("Rental Date (YYYY-MM-DD):"));
        rentalDateField = new JTextField(LocalDate.now().toString());
        form.add(rentalDateField);

        form.add(new JLabel("Return Date (YYYY-MM-DD):"));
        returnDateField = new JTextField(LocalDate.now().plusDays(3).toString());
        form.add(returnDateField);

        form.add(new JLabel("Discount Code (optional):"));
        discountField = new JTextField();
        form.add(discountField);

        form.add(new JLabel("Estimated Total:"));
        totalLabel = new JLabel("$0.00");
        form.add(totalLabel);

        container.add(form, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        JButton removeBtn = new JButton("Remove Selected");
        removeBtn.addActionListener(e -> {
            int row = cartTable.getSelectedRow();
            if (row >= 0) {
                controller.removeFromCart(row);
                reloadData();
            }
        });

        JButton clearBtn = new JButton("Clear Cart");
        clearBtn.addActionListener(e -> {
            controller.clearCart();
            reloadData();
        });

        JButton submitBtn = new JButton("Place Order");
        submitBtn.addActionListener(e -> placeOrder());

        btnPanel.add(removeBtn);
        btnPanel.add(clearBtn);
        btnPanel.add(submitBtn);
        container.add(btnPanel, BorderLayout.SOUTH);

        return container;
    }

    public void reloadData() {
        cartModel.setRowCount(0);
        for (CartItem ci : controller.getCart()) {
            Object[] row = {
                ci.getItem().getId(),
                ci.getItem().getName(),
                ci.getItem().getSize(),
                String.format("%.2f", ci.getItem().getRentalPrice()),
                ci.getQuantity(),
                String.format("%.2f", ci.getSubtotal())
            };
            cartModel.addRow(row);
        }
        totalLabel.setText(String.format("$%.2f", controller.getCartTotal()));
    }

    private void placeOrder() {
        if (!controller.isLoggedIn()) {
            JOptionPane.showMessageDialog(this, "Please login first.");
            mainFrame.openLoginDialog();
            return;
        }
        if (controller.isAdmin()) {
            JOptionPane.showMessageDialog(this,
                    "Backend only allows CUSTOMER accounts to place orders. Please login as a customer.",
                    "Role Notice", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            RentalOrder order = controller.submitOrder(
                    rentalDateField.getText().trim(),
                    returnDateField.getText().trim(),
                    discountField.getText().trim()
            );
            JOptionPane.showMessageDialog(this,
                    "Order #" + order.getId() + " created! Status: " + order.getStatus());
            mainFrame.refreshTabsOnly();
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Order failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
