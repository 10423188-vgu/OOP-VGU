package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;

final class CheckoutPage extends Ui.Page {
    private final RentalDesk desk;
    private final JComboBox<DemoSession.Customer> customer = new JComboBox<>();
    private final JComboBox<DemoSession.Garment> picker = new JComboBox<>();
    private final JTextField due = Ui.input("checkout.due");
    private final Ui.Grid table = new Ui.Grid("checkout.table",
            new String[]{"Item ID", "Garment", "Size", "Daily rate"}, 62, 210, 48, 123);
    private final JButton add = Ui.button("Add item", "checkout.add", Ui.Style.SECONDARY);
    private final JButton remove = Ui.button("Remove selected", "checkout.remove", Ui.Style.SECONDARY);
    private final JButton confirm = Ui.button("Confirm rental", "checkout.confirm", Ui.Style.PRIMARY);
    private final JLabel pickup = Ui.label(" ", 14, true, Ui.INK);
    private final JLabel days = Ui.label(" ", 14, true, Ui.INK);
    private final JLabel daily = Ui.label(" ", 14, true, Ui.INK);
    private final JLabel total = Ui.label(" ", 24, true, Ui.PINE);
    private final JTextArea hint = Ui.note(2);
    private DemoSession.Quote displayedQuote;
    private boolean updating;

    CheckoutPage(RentalDesk desk) {
        super("New rental", "Choose a customer, check the dates and review the price before confirming.");
        this.desk = desk;
        customer.setName("checkout.customer");
        picker.setName("checkout.picker");
        total.setName("checkout.total");
        hint.setName("checkout.hint");
        customer.setRenderer(placeholder("Choose a customer"));
        picker.setRenderer(placeholder("No garments available to add"));
        due.setText(LocalDate.now().toString());
        JPanel top = Ui.panel(new GridLayout(2, 1, 0, 10));
        JPanel fields = Ui.panel(new GridLayout(1, 2, 12, 0));
        fields.add(Ui.field("Customer", customer));
        fields.add(Ui.field("Return due (YYYY-MM-DD)", due));
        top.add(fields);
        JPanel pickerRow = Ui.panel(new BorderLayout(8, 0));
        pickerRow.add(picker);
        pickerRow.add(add, BorderLayout.EAST);
        top.add(Ui.field("Available garments", pickerRow));
        picker.getAccessibleContext().setAccessibleName("Available garments");
        main.add(top, BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        main.add(Ui.actions(remove), BorderLayout.SOUTH);

        side.add(Ui.title("Rental estimate", 23, Ui.INK), BorderLayout.NORTH);
        JPanel details = Ui.panel(new BorderLayout(0, 12));
        JPanel metrics = Ui.panel(new GridLayout(3, 1, 0, 12));
        metrics.add(Ui.metric("Pickup date", pickup));
        metrics.add(Ui.metric("Charged days", days));
        metrics.add(Ui.metric("Daily subtotal", daily));
        details.add(metrics, BorderLayout.NORTH);
        JTextArea explanation = Ui.note(3);
        explanation.setText("Both pickup and due dates count. A same-day rental costs one daily rate.");
        details.add(explanation);
        side.add(details);
        JPanel bottom = Ui.panel(new BorderLayout(0, 9));
        bottom.add(Ui.totalBox("Rental total", total), BorderLayout.NORTH);
        bottom.add(hint);
        bottom.add(confirm, BorderLayout.SOUTH);
        side.add(bottom, BorderLayout.SOUTH);

        customer.addActionListener(e -> {
            if (updating) return;
            desk.session.draftCustomer = (DemoSession.Customer) customer.getSelectedItem();
            updateQuote();
        });
        Ui.onChange(due, () -> { if (!updating) updateQuote(); });
        table.getSelectionModel().addListSelectionListener(e -> remove.setEnabled(table.selectedIndex() >= 0));
        add.addActionListener(e -> desk.act(() -> {
            DemoSession.Garment garment = (DemoSession.Garment) picker.getSelectedItem();
            if (garment == null) return;
            desk.session.addToDraft(garment);
            refresh();
            table.select(garment.id());
            desk.message(garment.id() + " added to the draft.", false);
        }));
        remove.addActionListener(e -> {
            int row = table.selectedIndex();
            if (row < 0) return;
            DemoSession.Garment garment = desk.session.draft.remove(row);
            refresh();
            desk.message(garment.id() + " removed from the draft.", false);
        });
        confirm.addActionListener(e -> desk.act(() -> {
            DemoSession.Ticket ticket;
            try {
                ticket = desk.session.confirm(due.getText(), displayedQuote);
            } catch (IllegalArgumentException ex) {
                updateQuote();
                throw ex;
            }
            due.setText(LocalDate.now().toString());
            desk.showTicket(ticket.id);
            desk.message("Rental " + ticket.id + " confirmed. The garments are now rented.", false);
        }));
    }

    private static DefaultListCellRenderer placeholder(String emptyText) {
        return new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value == null) setText(emptyText);
                setBorder(Ui.pad(4, 7, 4, 7));
                return this;
            }
        };
    }

    private void updateQuote() {
        DemoSession session = desk.session;
        pickup.setText(LocalDate.now().toString());
        daily.setText(Ui.money(session.dailySubtotal()));
        try {
            DemoSession.Quote quote = session.quote(due.getText());
            displayedQuote = quote;
            pickup.setText(quote.pickup().toString());
            days.setText(Long.toString(quote.days()));
            total.setText(Ui.money(quote.total()));
            hint.setForeground(Ui.MUTED);
            if (session.draftCustomer == null) hint.setText("Choose a customer to confirm this rental.");
            else if (session.draft.isEmpty()) hint.setText("Add at least one garment to the draft.");
            else hint.setText("Ready to confirm.");
            confirm.setEnabled(session.draftCustomer != null && !session.draft.isEmpty());
        } catch (IllegalArgumentException ex) {
            displayedQuote = null;
            days.setText("—");
            total.setText("—");
            hint.setForeground(Ui.RUST);
            hint.setText(ex.getMessage());
            confirm.setEnabled(false);
        }
    }

    @Override void refresh() {
        DemoSession session = desk.session;
        updating = true;
        try {
            customer.removeAllItems();
            for (DemoSession.Customer c : session.customers) customer.addItem(c);
            customer.setSelectedItem(session.draftCustomer);
            picker.removeAllItems();
            for (DemoSession.Garment item : session.catalog) {
                if (session.isAvailable(item) && !session.draft.contains(item)) picker.addItem(item);
            }
            add.setEnabled(picker.getItemCount() > 0);
            picker.setEnabled(picker.getItemCount() > 0);
            table.replace(session.draft.stream().map(item -> new String[]{item.id(), item.name(), item.size(),
                    Ui.money(item.dailyRate())}).toList());
        } finally {
            updating = false;
        }
        remove.setEnabled(table.selectedIndex() >= 0);
        summary.setText(Ui.count(session.draft.size(), "garment in draft", "garments in draft"));
        updateQuote();
        desk.updateDraftCount();
    }
}
