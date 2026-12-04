package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Staff view of rental status, item returns and recorded payments. */
final class LedgerPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("ledger.search");
    private final JComboBox<String> status = new JComboBox<>(new String[]{"All statuses",
            DeskSession.OPEN, DeskSession.PENDING, DeskSession.RETURNED, DeskSession.CANCELLED});
    private final Ui.Grid table = new Ui.Grid("ledger.table",
            new String[]{"Rental ID", "Customer", "Pickup", "Due", "Status"}, 70, 150, 100, 100, 100);
    private final JLabel count = Ui.label(" ", 13, false, Ui.MUTED);
    private final CardLayout detailCards = new CardLayout();
    private final JPanel details = Ui.panel(detailCards);
    private final JLabel ticketTitle = Ui.label(" ", 16, true, Ui.INK);
    private final JLabel person = Ui.label(" ", 13, false, Ui.MUTED);
    private final JTextArea garments = Ui.note(8);
    private final JLabel due = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel returned = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel total = Ui.label(" ", 22, true, Ui.PINE);
    private final JLabel rentalRemaining = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel depositHeld = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel feesRemaining = Ui.label(" ", 13, true, Ui.INK);
    private final JButton confirm = Ui.button("Confirm rental", "ledger.confirm", Ui.Style.PRIMARY);
    private final JButton cancel = Ui.button("Cancel pending", "ledger.cancelPending", Ui.Style.SECONDARY);
    private final JButton returnItem = Ui.button("Record item return", "ledger.returnItem", Ui.Style.PRIMARY);
    private final JButton payment = Ui.button("Record payment", "ledger.payment", Ui.Style.SECONDARY);
    private List<DeskSession.Ticket> visible = List.of();

    LedgerPage(RentalDesk desk) {
        super("Rental ledger", "Inspect a rental, record returns and track payments.");
        this.desk = desk;
        JPanel filters = Ui.panel(new BorderLayout(12, 0));
        filters.add(Ui.field("Search by rental ID or customer", search));
        status.setName("ledger.status");
        filters.add(Ui.field("Status", status), BorderLayout.EAST);
        main.add(filters, BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        main.add(count, BorderLayout.SOUTH);

        side.add(Ui.title("Rental details", 23, Ui.INK), BorderLayout.NORTH);
        JTextArea empty = Ui.note(3);
        empty.setText("Select a rental to see its garments, dates and agreed total.");
        details.add(empty, "empty");
        JPanel record = Ui.panel(new BorderLayout(0, 8));
        JPanel head = Ui.panel(new GridLayout(2, 1, 0, 3));
        head.add(ticketTitle);
        head.add(person);
        record.add(head, BorderLayout.NORTH);
        record.add(Ui.scroll(garments));
        JPanel bottom = Ui.stack();
        bottom.add(Ui.metric("Due date", due));
        bottom.add(Ui.metric("Returned on", returned));
        bottom.add(Ui.totalBox("Agreed total", total));
        bottom.add(Ui.metric("Rental left", rentalRemaining));
        bottom.add(Ui.metric("Deposit held", depositHeld));
        bottom.add(Ui.metric("Fees left", feesRemaining));
        bottom.add(Box.createVerticalStrut(8));
        for (JButton button : new JButton[]{confirm, cancel, returnItem, payment}) {
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
            bottom.add(button);
            bottom.add(Box.createVerticalStrut(5));
        }
        record.add(bottom, BorderLayout.SOUTH);
        details.add(record, "ticket");
        side.add(details);

        Ui.onChange(search, this::refresh);
        status.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showDetails();
        });
        confirm.addActionListener(e -> desk.act(() -> {
            DeskSession.Ticket ticket = selected();
            desk.session.confirmPending(ticket);
            refresh();
            table.select(ticket.id);
            desk.message(ticket.id + " confirmed.", false);
        }));
        cancel.addActionListener(e -> {
            DeskSession.Ticket ticket = selected();
            if (ticket == null) return;
            if (JOptionPane.showConfirmDialog(this, "Cancel " + ticket.id + "?",
                    "Cancel rental", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            desk.act(() -> {
                desk.session.cancelPending(ticket);
                refresh();
                desk.message(ticket.id + " cancelled.", false);
            });
        });
        returnItem.addActionListener(e -> showReturnDialog());
        payment.addActionListener(e -> showPaymentDialog());
    }

    private DeskSession.Ticket selected() {
        int row = table.selectedIndex();
        return row < 0 || row >= visible.size() ? null : visible.get(row);
    }

    private void showDetails() {
        DeskSession.Ticket ticket = selected();
        detailCards.show(details, ticket == null ? "empty" : "ticket");
        if (ticket == null) return;
        ticketTitle.setText(ticket.id + "  ·  " + ticket.status());
        person.setText(ticket.customer.toString());
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < ticket.garments.size(); i++) {
            DeskSession.Garment garment = ticket.garments.get(i);
            lines.append(garment.id()).append(" · ").append(garment.name())
                    .append("  ×").append(ticket.itemQuantities.get(i)).append('\n');
        }
        garments.setText(lines.toString());
        due.setText(ticket.quote.due().toString());
        try {
            var date = desk.session.returnedOn(ticket);
            returned.setText(date == null ? "—" : date.toString());
            DeskSession.PaymentSummary paid = desk.session.paymentSummary(ticket);
            rentalRemaining.setText(Ui.money(Math.max(0, ticket.quote.total() - paid.rentalPaid())));
            depositHeld.setText(Ui.money(Math.max(0, paid.depositPaid() - paid.depositRefunded())));
            feesRemaining.setText(Ui.money(Math.max(0, paid.feesDue() - paid.feesPaid())));
        } catch (RuntimeException error) {
            desk.message(error.getMessage(), true);
        }
        total.setText(Ui.money(ticket.quote.total()));
        confirm.setVisible(ticket.isPending());
        cancel.setVisible(ticket.isPending());
        returnItem.setVisible(ticket.isOpen());
        payment.setVisible(ticket.isOpen() || DeskSession.RETURNED.equals(ticket.status()));
    }

    private void showReturnDialog() {
        DeskSession.Ticket ticket = selected();
        if (ticket == null || !ticket.isOpen()) return;
        desk.act(() -> {
            Set<Long> done = desk.session.returnedItems(ticket);
            List<ItemChoice> choices = new ArrayList<>();
            for (int i = 0; i < ticket.itemKeys.size(); i++) {
                if (!done.contains(ticket.itemKeys.get(i))) {
                    choices.add(new ItemChoice(ticket.itemKeys.get(i),
                            ticket.garments.get(i).name() + " ×" + ticket.itemQuantities.get(i)));
                }
            }
            if (choices.isEmpty()) {
                desk.message("All items have already been returned.", false);
                return;
            }
            JComboBox<ItemChoice> item = new JComboBox<>(choices.toArray(new ItemChoice[0]));
            JComboBox<String> condition = new JComboBox<>(new String[]{"GOOD", "DAMAGED", "LOST"});
            JTextField lateFee = Ui.input("return.lateFee");
            JTextField damageFee = Ui.input("return.damageFee");
            lateFee.setText("0");
            damageFee.setText("0");
            JPanel form = Ui.stack();
            form.add(Ui.field("Item", item));
            form.add(Ui.field("Condition", condition));
            form.add(Ui.field("Late fee (VND)", lateFee));
            form.add(Ui.field("Damage fee (VND)", damageFee));
            form.add(Ui.label("DAMAGED or LOST removes this item from rentable stock.", 11, false, Ui.MUTED));
            if (JOptionPane.showConfirmDialog(this, form, "Record item return",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            long late = parseMoney(lateFee.getText());
            long damage = parseMoney(damageFee.getText());
            desk.session.recordReturn(ticket, ((ItemChoice) item.getSelectedItem()).key(),
                    (String) condition.getSelectedItem(), late, damage);
            refresh();
            table.select(ticket.id);
            desk.message("Item return recorded for " + ticket.id + ".", false);
        });
    }

    private void showPaymentDialog() {
        DeskSession.Ticket ticket = selected();
        if (ticket == null) return;
        desk.act(() -> {
            DeskSession.PaymentSummary paid = desk.session.paymentSummary(ticket);
            JComboBox<String> type = new JComboBox<>(new String[]{"RENTAL", "FEE", "DEPOSIT", "DEPOSIT_REFUND"});
            JComboBox<String> method = new JComboBox<>(new String[]{"CASH", "BANK_TRANSFER"});
            JTextField amount = Ui.input("payment.amount");
            amount.setText(Long.toString(Math.max(0, ticket.quote.total() - paid.rentalPaid())));
            type.addActionListener(event -> {
                String selectedType = (String) type.getSelectedItem();
                long suggested = switch (selectedType) {
                    case "RENTAL" -> Math.max(0, ticket.quote.total() - paid.rentalPaid());
                    case "FEE" -> Math.max(0, paid.feesDue() - paid.feesPaid());
                    case "DEPOSIT_REFUND" -> Math.max(0, paid.depositPaid() - paid.depositRefunded());
                    default -> 0;
                };
                amount.setText(Long.toString(suggested));
            });
            JPanel form = Ui.stack();
            form.add(Ui.label("Rental left: " + Ui.money(Math.max(0, ticket.quote.total() - paid.rentalPaid())),
                    12, false, Ui.MUTED));
            form.add(Ui.label("Fees left: " + Ui.money(Math.max(0, paid.feesDue() - paid.feesPaid())),
                    12, false, Ui.MUTED));
            form.add(Ui.label("Deposit held: " + Ui.money(Math.max(0, paid.depositPaid() - paid.depositRefunded())),
                    12, false, Ui.MUTED));
            form.add(Ui.field("Payment type", type));
            form.add(Ui.field("Method", method));
            form.add(Ui.field("Amount (VND)", amount));
            if (JOptionPane.showConfirmDialog(this, form, "Record payment",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            desk.session.recordPayment(ticket, (String) type.getSelectedItem(),
                    (String) method.getSelectedItem(), parseMoney(amount.getText()));
            showDetails();
            desk.message("Payment recorded for " + ticket.id + ".", false);
        });
    }

    private static long parseMoney(String input) {
        try {
            long value = Long.parseLong(input.strip());
            if (value < 0) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Enter a non-negative whole VND amount.");
        }
    }

    private record ItemChoice(long key, String label) {
        @Override public String toString() { return label; }
    }

    void reveal(String id) {
        search.setText("");
        status.setSelectedIndex(0);
        refresh();
        table.select(id);
    }

    @Override void refresh() {
        String filter = (String) status.getSelectedItem();
        visible = desk.session.tickets.stream()
                .filter(t -> "All statuses".equals(filter) || t.status().equals(filter))
                .filter(t -> DeskSession.matches(search.getText(), t.id, t.customer.id(), t.customer.name(),
                        t.customer.phone())).toList();
        table.replace(visible.stream().map(t -> new String[]{t.id, t.customer.name(),
                t.quote.pickup().toString(), t.quote.due().toString(), t.status()}).toList());
        long open = desk.session.tickets.stream().filter(DeskSession.Ticket::isOpen).count();
        long returnedCount = desk.session.tickets.stream()
                .filter(t -> DeskSession.RETURNED.equals(t.status())).count();
        summary.setText(open + " open  ·  " + returnedCount + " returned");
        count.setText(visible.isEmpty() ? "No matching rentals"
                : Ui.count(visible.size(), "rental shown", "rentals shown"));
        showDetails();
    }
}
