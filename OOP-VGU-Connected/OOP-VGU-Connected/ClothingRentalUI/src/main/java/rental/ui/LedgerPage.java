package rental.ui;

import rental.api.Models;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class LedgerPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("ledger.search");
    private final JComboBox<String> status = new JComboBox<>(
            new String[]{"All statuses", "PENDING", "CONFIRMED", "COMPLETED", "CANCELLED"});
    private final Ui.Grid table = new Ui.Grid("ledger.table",
            new String[]{"Order ID", "Customer ID", "Pickup", "Due", "Total", "Status"},
            70, 90, 95, 95, 110, 100);
    private final JLabel count = Ui.label(" ", 13, false, Ui.MUTED);
    private final JButton refreshBtn = Ui.button("Refresh", "ledger.refresh", Ui.Style.SECONDARY);

    private final CardLayout detailCards = new CardLayout();
    private final JPanel details = Ui.panel(detailCards);
    private final JLabel orderTitle = Ui.label(" ", 16, true, Ui.INK);
    private final JLabel person = Ui.label(" ", 13, false, Ui.MUTED);
    private final Ui.ItemList itemsList = new Ui.ItemList("No items.");
    private final JLabel due = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel paymentInfo = Ui.label("—", 13, true, Ui.INK);
    private final JLabel returnInfo = Ui.label("—", 13, true, Ui.INK);
    private final JLabel total = Ui.label(" ", 22, true, Ui.PINE);

    private final JButton confirmBtn = Ui.button("Confirm order", "ledger.confirmOrder", Ui.Style.PRIMARY);
    private final JButton cancelBtn = Ui.button("Cancel order", "ledger.cancelOrder", Ui.Style.SECONDARY);
    private final JButton paymentBtn = Ui.button("Record payment", "ledger.payment", Ui.Style.SECONDARY);
    private final JButton returnBtn = Ui.button("Mark returned", "ledger.return", Ui.Style.PRIMARY);

    private List<Models.RentalOrder> visible = List.of();
    private List<Models.ReturnRecord> selectedReturns = List.of();
    private String revealOrderId;

    LedgerPage(RentalDesk desk) {
        super("Rental ledger", "Live orders from PostgreSQL. Admins can confirm, record payments and returns.");
        this.desk = desk;

        JPanel filters = Ui.panel(new BorderLayout(12, 0));
        filters.add(Ui.field("Search by order ID, customer ID or status", search));
        status.setName("ledger.status");
        filters.add(Ui.field("Status", status), BorderLayout.EAST);
        main.add(filters, BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        JPanel foot = Ui.panel(new BorderLayout());
        foot.add(refreshBtn, BorderLayout.WEST);
        foot.add(count, BorderLayout.EAST);
        main.add(foot, BorderLayout.SOUTH);

        side.add(Ui.title("Order details", 23, Ui.INK), BorderLayout.NORTH);
        JTextArea empty = Ui.note(3);
        empty.setText("Sign in and select an order to inspect items, payments and return status.");
        details.add(empty, "empty");

        JPanel record = Ui.panel(new BorderLayout(0, 8));
        JPanel head = Ui.panel(new GridLayout(2, 1, 0, 3));
        head.add(orderTitle);
        head.add(person);
        record.add(head, BorderLayout.NORTH);
        record.add(itemsList);

        JPanel bottom = Ui.panel(new BorderLayout(0, 8));
        JPanel metrics = Ui.panel(new GridLayout(3, 1, 0, 4));
        metrics.add(Ui.metric("Due date", due));
        metrics.add(Ui.metric("Payments", paymentInfo));
        metrics.add(Ui.metric("Returns", returnInfo));
        bottom.add(metrics, BorderLayout.NORTH);
        bottom.add(Ui.totalBox("Order total", total), BorderLayout.CENTER);

        JPanel btnGrid = Ui.panel(new GridLayout(2, 2, 6, 6));
        btnGrid.add(confirmBtn);
        btnGrid.add(cancelBtn);
        btnGrid.add(paymentBtn);
        btnGrid.add(returnBtn);
        bottom.add(btnGrid, BorderLayout.SOUTH);

        record.add(bottom, BorderLayout.SOUTH);
        details.add(record, "order");
        side.add(details);

        Ui.onChange(search, this::renderTable);
        status.addActionListener(e -> renderTable());
        refreshBtn.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showDetails();
        });

        confirmBtn.addActionListener(e -> {
            Models.RentalOrder order = selected();
            if (order == null) return;
            desk.runAsync("Confirming order #" + order.id() + "...",
                    () -> desk.session.api.confirmOrder(order.id()),
                    updated -> {
                        desk.message("Order #" + updated.id() + " confirmed.", false);
                        refresh();
                    });
        });

        cancelBtn.addActionListener(e -> {
            Models.RentalOrder order = selected();
            if (order == null) return;
            desk.runAsync("Cancelling order #" + order.id() + "...",
                    () -> desk.session.api.cancelOrder(order.id()),
                    updated -> {
                        desk.message("Order #" + updated.id() + " cancelled.", false);
                        refresh();
                    });
        });

        paymentBtn.addActionListener(e -> openPaymentDialog());
        returnBtn.addActionListener(e -> openReturnDialog());
    }

    private Models.RentalOrder selected() {
        int row = table.selectedIndex();
        return row < 0 || row >= visible.size() ? null : visible.get(row);
    }

    private void showDetails() {
        Models.RentalOrder order = selected();
        detailCards.show(details, order == null ? "empty" : "order");
        if (order == null) return;

        orderTitle.setText("Order #" + order.id() + " · " + order.status());
        person.setText("Customer ID #" + order.customerId() + " · Pickup " + order.rentalDate());
        due.setText(order.expectedReturnDate().toString());
        total.setText(Ui.money(order.totalPrice()));
        paymentInfo.setText("Loading...");
        returnInfo.setText("Loading...");
        selectedReturns = List.of();

        List<Models.RentalItem> items = order.items() == null ? List.of() : order.items();
        itemsList.showItems(items.stream()
                .map(i -> new Ui.DisplayItem(
                        desk.session.clothingName(i.clothingId()) + " × " + i.quantity(),
                        "Item #" + i.id() + " · " + Ui.money(i.rentalPrice()) + "/day"))
                .toList());

        boolean admin = desk.session.isAdmin();
        boolean isPending = "PENDING".equals(order.status());
        boolean isConfirmed = "CONFIRMED".equals(order.status());

        confirmBtn.setEnabled(admin && isPending);
        cancelBtn.setEnabled(isPending);
        paymentBtn.setEnabled(admin && (isPending || isConfirmed));
        returnBtn.setEnabled(admin && isConfirmed);

        long targetOrderId = order.id();
        desk.runAsync(null, () -> {
            List<Models.Payment> pays = desk.session.api.orderPayments(targetOrderId);
            List<Models.ReturnRecord> rets = desk.session.api.orderReturns(targetOrderId);
            return new Object[]{pays, rets};
        }, data -> {
            Models.RentalOrder current = selected();
            if (current == null || current.id() != targetOrderId) return;
            @SuppressWarnings("unchecked")
            List<Models.Payment> pays = (List<Models.Payment>) data[0];
            @SuppressWarnings("unchecked")
            List<Models.ReturnRecord> rets = (List<Models.ReturnRecord>) data[1];
            selectedReturns = rets;

            BigDecimal paid = pays.stream()
                    .filter(p -> "PAID".equals(p.status()))
                    .map(Models.Payment::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            paymentInfo.setText(pays.size() + " record(s) · " + Ui.money(paid));
            returnInfo.setText(rets.size() + " / " + items.size() + " item(s)");
        });
    }

    private void openPaymentDialog() {
        Models.RentalOrder order = selected();
        if (order == null || !desk.session.isAdmin()) return;
        JTextField amount = Ui.input("pay.amount");
        amount.setText(order.totalPrice().toPlainString());
        JComboBox<String> method = new JComboBox<>(new String[]{"CASH", "TRANSFER", "CARD"});
        JComboBox<String> type = new JComboBox<>(new String[]{"RENTAL", "DEPOSIT", "FEE", "DEPOSIT_REFUND"});

        JPanel form = Ui.stack();
        form.add(Ui.field("Amount (VND)", amount));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Payment method", method));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Payment type", type));

        int res = JOptionPane.showConfirmDialog(this, form, "Record payment for Order #" + order.id(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        desk.runAsync("Recording payment...", () -> desk.session.api.recordPayment(
                order.id(),
                new BigDecimal(amount.getText().strip()),
                (String) method.getSelectedItem(),
                (String) type.getSelectedItem()
        ), p -> {
            desk.message("Recorded " + p.type() + " payment #" + p.id() + ".", false);
            showDetails();
        });
    }

    private void openReturnDialog() {
        Models.RentalOrder order = selected();
        if (order == null || !desk.session.isAdmin()) return;
        List<Models.RentalItem> items = order.items() == null ? List.of() : order.items();
        Set<Long> alreadyReturned = new HashSet<>();
        for (Models.ReturnRecord r : selectedReturns) alreadyReturned.add(r.rentalItemId());
        List<Models.RentalItem> pendingItems = items.stream()
                .filter(i -> !alreadyReturned.contains(i.id()))
                .toList();
        if (pendingItems.isEmpty()) {
            desk.message("All items on Order #" + order.id() + " are already returned.", false);
            return;
        }

        JTextField returnDate = Ui.input("ret.date");
        returnDate.setText(LocalDate.now().toString());
        JComboBox<String> condition = new JComboBox<>(new String[]{"GOOD", "DAMAGED", "LOST"});
        JTextField lateFee = Ui.input("ret.late");
        lateFee.setText("0");
        JTextField damageFee = Ui.input("ret.damage");
        damageFee.setText("0");

        JPanel form = Ui.stack();
        form.add(Ui.label("Recording return for " + pendingItems.size() + " item(s).", 13, true, Ui.INK));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Actual return date (YYYY-MM-DD)", returnDate));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Condition", condition));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Late fee (VND)", lateFee));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Damage fee (VND)", damageFee));

        int res = JOptionPane.showConfirmDialog(this, form, "Mark Order #" + order.id() + " Returned",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        desk.runAsync("Recording return(s)...", () -> {
            LocalDate date = LocalDate.parse(returnDate.getText().strip());
            String cond = (String) condition.getSelectedItem();
            BigDecimal late = new BigDecimal(lateFee.getText().strip());
            BigDecimal dmg = new BigDecimal(damageFee.getText().strip());
            for (int i = 0; i < pendingItems.size(); i++) {
                Models.RentalItem item = pendingItems.get(i);
                desk.session.api.recordReturn(item.id(), date, cond,
                        i == 0 ? late : BigDecimal.ZERO,
                        i == 0 ? dmg : BigDecimal.ZERO);
            }
            return pendingItems.size();
        }, n -> {
            desk.message("Recorded return for " + n + " item(s) on Order #" + order.id() + ".", false);
            refresh();
        });
    }

    void reveal(String id) {
        revealOrderId = id;
        search.setText("");
        status.setSelectedIndex(0);
    }

    private void renderTable() {
        String filter = (String) status.getSelectedItem();
        visible = desk.session.orders.stream()
                .filter(o -> "All statuses".equals(filter) || o.status().equals(filter))
                .filter(o -> AppSession.matches(search.getText(),
                        Long.toString(o.id()), Long.toString(o.customerId()), o.status()))
                .toList();

        table.replace(visible.stream().map(o -> new String[]{
                Long.toString(o.id()),
                "#" + o.customerId(),
                o.rentalDate().toString(),
                o.expectedReturnDate().toString(),
                Ui.money(o.totalPrice()),
                o.status()
        }).toList());

        if (revealOrderId != null) {
            table.select(revealOrderId);
            revealOrderId = null;
        }
        long pending = desk.session.orders.stream().filter(o -> "PENDING".equals(o.status())).count();
        long confirmed = desk.session.orders.stream().filter(o -> "CONFIRMED".equals(o.status())).count();
        summary.setText(pending + " pending · " + confirmed + " confirmed");
        if (!desk.session.isLoggedIn()) count.setText("Sign in to view orders.");
        else if (desk.session.orders.isEmpty()) count.setText("No orders yet.");
        else count.setText(visible.isEmpty() ? "No matching orders" : Ui.count(visible.size(), "order shown", "orders shown"));
        showDetails();
    }

    @Override void refresh() {
        if (!desk.session.isLoggedIn()) {
            desk.session.orders = List.of();
            renderTable();
            return;
        }
        desk.runAsync("Loading orders...", desk.session.api::orders, orders -> {
            desk.session.orders = orders;
            renderTable();
            desk.message("Loaded " + orders.size() + " order(s).", false);
        });
    }
}
