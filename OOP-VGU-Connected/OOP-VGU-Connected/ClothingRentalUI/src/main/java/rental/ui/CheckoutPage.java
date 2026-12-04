package rental.ui;

import rental.api.Models;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;

final class CheckoutPage extends Ui.Page {
    private final RentalDesk desk;
    private final JLabel accountLabel = Ui.label("Not signed in", 14, true, Ui.INK);
    private final JButton switchAccount = Ui.button("Switch account", "checkout.switch", Ui.Style.SECONDARY);
    private final JComboBox<Models.ClothingItem> picker = new JComboBox<>();
    private final JTextField pickupInput = Ui.input("checkout.pickup");
    private final JTextField dueInput = Ui.input("checkout.due");
    private final JTextField discountInput = Ui.input("checkout.discount");
    private final Ui.Grid table = new Ui.Grid("checkout.table",
            new String[]{"ID", "Garment", "Size", "Qty", "Daily subtotal"}, 50, 195, 50, 45, 115);
    private final JButton add = Ui.button("Add item", "checkout.add", Ui.Style.SECONDARY);
    private final JButton remove = Ui.button("Remove selected", "checkout.remove", Ui.Style.SECONDARY);
    private final JButton confirm = Ui.button("Confirm rental", "checkout.confirm", Ui.Style.PRIMARY);
    private final JLabel days = Ui.label(" ", 14, true, Ui.INK);
    private final JLabel daily = Ui.label(" ", 14, true, Ui.INK);
    private final JLabel total = Ui.label(" ", 24, true, Ui.PINE);
    private final JTextArea hint = Ui.note(3);
    private boolean updating;

    CheckoutPage(RentalDesk desk) {
        super("New rental", "Review your dates, items and submit the order to the Backend API.");
        this.desk = desk;
        picker.setName("checkout.picker");
        total.setName("checkout.total");
        hint.setName("checkout.hint");
        picker.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value == null) setText("No garments available");
                setBorder(Ui.pad(4, 7, 4, 7));
                return this;
            }
        });

        pickupInput.setText(LocalDate.now().toString());
        dueInput.setText(LocalDate.now().plusDays(2).toString());

        JPanel top = Ui.panel(new GridLayout(3, 1, 0, 10));
        JPanel customerRow = Ui.panel(new BorderLayout(10, 0));
        customerRow.add(accountLabel, BorderLayout.CENTER);
        customerRow.add(switchAccount, BorderLayout.EAST);
        top.add(Ui.field("Signed-in customer", customerRow));

        JPanel dates = Ui.panel(new GridLayout(1, 3, 10, 0));
        dates.add(Ui.field("Pickup (YYYY-MM-DD)", pickupInput));
        dates.add(Ui.field("Return due (YYYY-MM-DD)", dueInput));
        dates.add(Ui.field("Discount code (optional)", discountInput));
        top.add(dates);

        JPanel pickerRow = Ui.panel(new BorderLayout(8, 0));
        pickerRow.add(picker);
        pickerRow.add(add, BorderLayout.EAST);
        top.add(Ui.field("Add garment from catalog", pickerRow));

        main.add(top, BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        main.add(Ui.actions(remove), BorderLayout.SOUTH);

        side.add(Ui.title("Rental estimate", 23, Ui.INK), BorderLayout.NORTH);
        JPanel details = Ui.panel(new BorderLayout(0, 12));
        JPanel metrics = Ui.panel(new GridLayout(2, 1, 0, 12));
        metrics.add(Ui.metric("Charged days", days));
        metrics.add(Ui.metric("Daily subtotal", daily));
        details.add(metrics, BorderLayout.NORTH);
        JTextArea explanation = Ui.note(3);
        explanation.setText("Both pickup and due dates count. Server recalculates final total and applies discount codes.");
        details.add(explanation);
        side.add(details);

        JPanel bottom = Ui.panel(new BorderLayout(0, 9));
        bottom.add(Ui.totalBox("Estimated total", total), BorderLayout.NORTH);
        bottom.add(hint);
        bottom.add(confirm, BorderLayout.SOUTH);
        side.add(bottom, BorderLayout.SOUTH);

        switchAccount.addActionListener(e -> desk.openLogin());
        Ui.onChange(pickupInput, () -> { if (!updating) updateQuote(); });
        Ui.onChange(dueInput, () -> { if (!updating) updateQuote(); });
        table.getSelectionModel().addListSelectionListener(e -> remove.setEnabled(table.selectedIndex() >= 0));

        add.addActionListener(e -> desk.act(() -> {
            Models.ClothingItem item = (Models.ClothingItem) picker.getSelectedItem();
            if (item == null) return;
            desk.session.addToDraft(item);
            refresh();
            table.select(Long.toString(item.id()));
            desk.message("#" + item.id() + " added to draft.", false);
        }));

        remove.addActionListener(e -> {
            int row = table.selectedIndex();
            if (row < 0 || row >= desk.session.draft.size()) return;
            Models.DraftLine removed = desk.session.draft.remove(row);
            refresh();
            desk.message("#" + removed.item().id() + " removed from draft.", false);
        });

        confirm.addActionListener(e -> submitOrder());
    }

    private void submitOrder() {
        Models.Quote quote;
        try {
            quote = desk.session.quote(pickupInput.getText(), dueInput.getText());
        } catch (IllegalArgumentException ex) {
            desk.message(ex.getMessage(), true);
            return;
        }
        String code = discountInput.getText().strip();
        confirm.setEnabled(false);
        desk.runAsync("Submitting order to Backend...", () ->
                desk.session.api.createOrder(quote.pickup(), quote.due(), code.isEmpty() ? null : code, desk.session.draft),
                order -> {
                    desk.session.draft.clear();
                    discountInput.setText("");
                    desk.updateDraftCount();
                    desk.showOrder(order.id());
                    desk.message("Order #" + order.id() + " created with status " + order.status() + ".", false);
                });
    }

    private void updateQuote() {
        AppSession session = desk.session;
        daily.setText(Ui.money(session.dailySubtotal()));
        Models.User user = session.api.currentUser();
        try {
            Models.Quote quote = session.quote(pickupInput.getText(), dueInput.getText());
            days.setText(Long.toString(quote.days()));
            total.setText(Ui.money(quote.total()));
            if (user == null) {
                hint.setForeground(Ui.RUST);
                hint.setText("Sign in as a CUSTOMER account to place this rental.");
                confirm.setEnabled(false);
            } else if (user.isAdmin()) {
                hint.setForeground(Ui.RUST);
                hint.setText("ADMIN accounts cannot place orders. Switch to a CUSTOMER account.");
                confirm.setEnabled(false);
            } else if (session.draft.isEmpty()) {
                hint.setForeground(Ui.MUTED);
                hint.setText("Add at least one garment to the draft.");
                confirm.setEnabled(false);
            } else {
                hint.setForeground(Ui.GREEN);
                hint.setText("Ready to submit order as " + user.fullName() + ".");
                confirm.setEnabled(true);
            }
        } catch (IllegalArgumentException ex) {
            days.setText("—");
            total.setText("—");
            hint.setForeground(Ui.RUST);
            hint.setText(ex.getMessage());
            confirm.setEnabled(false);
        }
    }

    @Override void refresh() {
        AppSession session = desk.session;
        updating = true;
        try {
            Models.User user = session.api.currentUser();
            if (user == null) {
                accountLabel.setText("Not signed in (Guest)");
                accountLabel.setForeground(Ui.RUST);
            } else {
                accountLabel.setText(user.fullName() + " · " + user.email() + " (" + user.role() + ")");
                accountLabel.setForeground(user.isCustomer() ? Ui.GREEN : Ui.AMBER);
            }

            picker.removeAllItems();
            for (Models.ClothingItem item : session.catalog) {
                if (item.active() && item.stockQuantity() > 0) picker.addItem(item);
            }
            add.setEnabled(picker.getItemCount() > 0);
            picker.setEnabled(picker.getItemCount() > 0);

            table.replace(session.draft.stream().map(line -> new String[]{
                    Long.toString(line.item().id()),
                    line.item().name(),
                    line.item().size(),
                    Integer.toString(line.quantity()),
                    Ui.money(line.dailySubtotal())
            }).toList());
        } finally {
            updating = false;
        }
        remove.setEnabled(table.selectedIndex() >= 0);
        int totalQty = session.draft.stream().mapToInt(Models.DraftLine::quantity).sum();
        summary.setText(Ui.count(totalQty, "garment in draft", "garments in draft"));
        updateQuote();
        desk.updateDraftCount();
    }
}
