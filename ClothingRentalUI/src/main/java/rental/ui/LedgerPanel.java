package rental.ui;

import rental.controller.ApiException;
import rental.controller.RentalController;
import rental.model.Payment;
import rental.model.RentalItem;
import rental.model.RentalOrder;
import rental.model.ReturnRecord;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;

public class LedgerPanel extends JPanel {
    private RentalController controller;
    private MainFrame mainFrame;

    private DefaultTableModel ordersModel;
    private JTable ordersTable;

    private DefaultTableModel itemsModel;
    private DefaultTableModel paymentsModel;
    private DefaultTableModel returnsModel;

    private JButton confirmBtn;
    private JButton paymentBtn;
    private JButton returnBtn;

    private ArrayList<RentalOrder> displayedOrders;

    public LedgerPanel(RentalController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;
        this.displayedOrders = new ArrayList<RentalOrder>();

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(createActionBar(), BorderLayout.NORTH);
        add(createTablesSplit(), BorderLayout.CENTER);
    }

    private JPanel createActionBar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 5));

        JButton refreshBtn = new JButton("Refresh Orders");
        refreshBtn.addActionListener(e -> mainFrame.refreshAll());
        panel.add(refreshBtn);

        JButton cancelBtn = new JButton("Cancel Order");
        cancelBtn.addActionListener(e -> cancelSelectedOrder());
        panel.add(cancelBtn);

        confirmBtn = new JButton("Confirm Order (Admin)");
        confirmBtn.addActionListener(e -> confirmSelectedOrder());
        panel.add(confirmBtn);

        paymentBtn = new JButton("Record Payment (Admin)");
        paymentBtn.addActionListener(e -> showPaymentDialog());
        panel.add(paymentBtn);

        returnBtn = new JButton("Record Return (Admin)");
        returnBtn.addActionListener(e -> showReturnDialog());
        panel.add(returnBtn);

        return panel;
    }

    private JSplitPane createTablesSplit() {
        String[] orderCols = {"Order ID", "Customer ID", "Rental Date", "Return Date", "Total ($)", "Status"};
        ordersModel = new DefaultTableModel(orderCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ordersTable = new JTable(ordersModel);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersTable.setRowHeight(24);
        ordersTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedOrderDetails();
            }
        });

        JTabbedPane detailTabs = new JTabbedPane();

        String[] itemCols = {"Rental Item ID", "Clothing ID", "Quantity", "Price ($)"};
        itemsModel = new DefaultTableModel(itemCols, 0);
        detailTabs.addTab("Order Items", new JScrollPane(new JTable(itemsModel)));

        String[] payCols = {"Payment ID", "Amount ($)", "Method", "Type", "Status"};
        paymentsModel = new DefaultTableModel(payCols, 0);
        detailTabs.addTab("Payments", new JScrollPane(new JTable(paymentsModel)));

        String[] retCols = {"Return ID", "Rental Item ID", "Actual Return", "Condition", "Late Fee", "Damage Fee"};
        returnsModel = new DefaultTableModel(retCols, 0);
        detailTabs.addTab("Returns", new JScrollPane(new JTable(returnsModel)));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(ordersTable), detailTabs);
        split.setDividerLocation(230);
        return split;
    }

    public void reloadData() {
        boolean isAdmin = controller.isAdmin();
        confirmBtn.setVisible(isAdmin);
        paymentBtn.setVisible(isAdmin);
        returnBtn.setVisible(isAdmin);

        ordersModel.setRowCount(0);
        itemsModel.setRowCount(0);
        paymentsModel.setRowCount(0);
        returnsModel.setRowCount(0);

        displayedOrders = controller.getOrders();
        for (RentalOrder o : displayedOrders) {
            Object[] row = {
                o.getId(),
                o.getCustomerId(),
                o.getRentalDate(),
                o.getExpectedReturnDate(),
                String.format("%.2f", o.getTotalPrice()),
                o.getStatus()
            };
            ordersModel.addRow(row);
        }
    }

    private RentalOrder getSelectedOrder() {
        int row = ordersTable.getSelectedRow();
        if (row < 0 || row >= displayedOrders.size()) {
            return null;
        }
        return displayedOrders.get(row);
    }

    private void loadSelectedOrderDetails() {
        itemsModel.setRowCount(0);
        paymentsModel.setRowCount(0);
        returnsModel.setRowCount(0);

        RentalOrder order = getSelectedOrder();
        if (order == null) {
            return;
        }

        if (order.getItems() != null) {
            for (RentalItem ri : order.getItems()) {
                itemsModel.addRow(new Object[]{
                    ri.getId(),
                    ri.getClothingId(),
                    ri.getQuantity(),
                    String.format("%.2f", ri.getRentalPrice())
                });
            }
        }

        try {
            ArrayList<Payment> payments = controller.getPayments(order.getId());
            for (Payment p : payments) {
                paymentsModel.addRow(new Object[]{
                    p.getId(),
                    String.format("%.2f", p.getAmount()),
                    p.getMethod(),
                    p.getType(),
                    p.getStatus()
                });
            }

            ArrayList<ReturnRecord> returns = controller.getReturns(order.getId());
            for (ReturnRecord r : returns) {
                returnsModel.addRow(new Object[]{
                    r.getId(),
                    r.getRentalItemId(),
                    r.getActualReturnDate(),
                    r.getCondition(),
                    String.format("%.2f", r.getLateFee()),
                    String.format("%.2f", r.getDamageFee())
                });
            }
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Cannot load details: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void confirmSelectedOrder() {
        RentalOrder order = getSelectedOrder();
        if (order == null) {
            JOptionPane.showMessageDialog(this, "Please select an order first.");
            return;
        }
        try {
            controller.confirmOrder(order.getId());
            mainFrame.refreshTabsOnly();
            JOptionPane.showMessageDialog(this, "Order #" + order.getId() + " confirmed.");
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cancelSelectedOrder() {
        RentalOrder order = getSelectedOrder();
        if (order == null) {
            JOptionPane.showMessageDialog(this, "Please select an order first.");
            return;
        }
        try {
            controller.cancelOrder(order.getId());
            mainFrame.refreshTabsOnly();
            JOptionPane.showMessageDialog(this, "Order #" + order.getId() + " cancelled.");
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showPaymentDialog() {
        RentalOrder order = getSelectedOrder();
        if (order == null) {
            JOptionPane.showMessageDialog(this, "Please select an order first.");
            return;
        }

        JTextField amountField = new JTextField(String.valueOf(order.getTotalPrice()));
        JComboBox<String> methodBox = new JComboBox<String>(new String[]{"CASH", "BANK_TRANSFER"});
        JComboBox<String> typeBox = new JComboBox<String>(new String[]{"RENTAL", "DEPOSIT", "DEPOSIT_REFUND", "FEE"});

        JPanel form = new JPanel(new GridLayout(3, 2, 6, 6));
        form.add(new JLabel("Amount ($):"));
        form.add(amountField);
        form.add(new JLabel("Method:"));
        form.add(methodBox);
        form.add(new JLabel("Type:"));
        form.add(typeBox);

        int res = JOptionPane.showConfirmDialog(this, form,
                "Record Payment for Order #" + order.getId(), JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            try {
                double amount = Double.parseDouble(amountField.getText().trim());
                String method = (String) methodBox.getSelectedItem();
                String type = (String) typeBox.getSelectedItem();
                controller.recordPayment(order.getId(), amount, method, type);
                loadSelectedOrderDetails();
                JOptionPane.showMessageDialog(this, "Payment recorded!");
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Amount must be a valid number.");
            } catch (ApiException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showReturnDialog() {
        RentalOrder order = getSelectedOrder();
        if (order == null || order.getItems() == null || order.getItems().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select an order that has rental items.");
            return;
        }

        JComboBox<Long> itemIdBox = new JComboBox<Long>();
        for (RentalItem ri : order.getItems()) {
            itemIdBox.addItem(ri.getId());
        }
        JTextField dateField = new JTextField(LocalDate.now().toString());
        JComboBox<String> conditionBox = new JComboBox<String>(new String[]{"GOOD", "DAMAGED", "LOST"});
        JTextField lateFeeField = new JTextField("0");
        JTextField damageFeeField = new JTextField("0");

        JPanel form = new JPanel(new GridLayout(5, 2, 6, 6));
        form.add(new JLabel("Rental Item ID:"));
        form.add(itemIdBox);
        form.add(new JLabel("Return Date (YYYY-MM-DD):"));
        form.add(dateField);
        form.add(new JLabel("Condition:"));
        form.add(conditionBox);
        form.add(new JLabel("Late Fee ($):"));
        form.add(lateFeeField);
        form.add(new JLabel("Damage Fee ($):"));
        form.add(damageFeeField);

        int res = JOptionPane.showConfirmDialog(this, form,
                "Record Return for Order #" + order.getId(), JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            try {
                long rentalItemId = (Long) itemIdBox.getSelectedItem();
                String date = dateField.getText().trim();
                String condition = (String) conditionBox.getSelectedItem();
                double lateFee = Double.parseDouble(lateFeeField.getText().trim());
                double damageFee = Double.parseDouble(damageFeeField.getText().trim());

                controller.recordReturn(rentalItemId, date, condition, lateFee, damageFee);
                mainFrame.refreshTabsOnly();
                loadSelectedOrderDetails();
                JOptionPane.showMessageDialog(this, "Return recorded!");
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Fees must be valid numbers.");
            } catch (ApiException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
