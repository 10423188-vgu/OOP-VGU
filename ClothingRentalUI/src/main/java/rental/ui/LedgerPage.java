package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

final class LedgerPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("ledger.search");
    private final JComboBox<String> status = new JComboBox<>(new String[]{"All statuses", "Open", "Returned"});
    private final Ui.Grid table = new Ui.Grid("ledger.table",
            new String[]{"Rental ID", "Customer", "Pickup", "Due", "Status"}, 70, 150, 100, 100, 100);
    private final JLabel count = Ui.label(" ", 13, false, Ui.MUTED);
    private final CardLayout detailCards = new CardLayout();
    private final JPanel details = Ui.panel(detailCards);
    private final JLabel ticketTitle = Ui.label(" ", 16, true, Ui.INK);
    private final JLabel person = Ui.label(" ", 13, false, Ui.MUTED);
    private final Ui.ItemList garments = new Ui.ItemList("No garments.");
    private final JLabel due = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel returned = Ui.label(" ", 13, true, Ui.INK);
    private final JLabel total = Ui.label(" ", 22, true, Ui.PINE);
    private final JButton mark = Ui.button("Mark returned", "ledger.mark", Ui.Style.PRIMARY);
    private final CardLayout returnCards = new CardLayout();
    private final JPanel returnArea = Ui.panel(returnCards);
    private String pendingReturnId;
    private List<DemoSession.Ticket> visible = List.of();

    LedgerPage(RentalDesk desk) {
        super("Rental ledger", "Find a rental, inspect its garments and record a return.");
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
        JPanel record = Ui.panel(new BorderLayout(0, 9));
        JPanel head = Ui.panel(new GridLayout(2, 1, 0, 3));
        head.add(ticketTitle);
        head.add(person);
        record.add(head, BorderLayout.NORTH);
        record.add(garments);

        JPanel bottom = Ui.panel(new BorderLayout(0, 9));
        JPanel dates = Ui.panel(new GridLayout(2, 1, 0, 5));
        dates.add(Ui.metric("Due date", due));
        dates.add(Ui.metric("Returned on", returned));
        bottom.add(dates, BorderLayout.NORTH);
        bottom.add(Ui.totalBox("Agreed total", total));
        returnArea.add(mark, "mark");
        JPanel confirmation = Ui.panel(new BorderLayout(6, 0));
        JButton yes = Ui.button("Confirm return", "ledger.confirm", Ui.Style.PRIMARY);
        JButton no = Ui.button("Keep open", "ledger.cancel", Ui.Style.SECONDARY);
        yes.setBorder(Ui.pad(9, 8, 9, 8));
        no.setBorder(Ui.pad(9, 8, 9, 8));
        confirmation.add(yes);
        confirmation.add(no, BorderLayout.EAST);
        returnArea.add(confirmation, "confirm");
        bottom.add(returnArea, BorderLayout.SOUTH);
        record.add(bottom, BorderLayout.SOUTH);
        details.add(record, "ticket");
        side.add(details);

        Ui.onChange(search, this::refresh);
        status.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                clearReturnPrompt();
                showDetails();
            }
        });
        mark.addActionListener(e -> {
            DemoSession.Ticket ticket = selected();
            if (ticket == null || !ticket.isOpen()) return;
            pendingReturnId = ticket.id;
            showDetails();
            desk.message("Return all garments on " + ticket.id + "?", false);
            no.requestFocusInWindow();
        });
        no.addActionListener(e -> {
            pendingReturnId = null;
            showDetails();
            desk.message("Return cancelled. The rental is still open.", false);
            mark.requestFocusInWindow();
        });
        yes.addActionListener(e -> desk.act(() -> {
            DemoSession.Ticket ticket = selected();
            if (ticket == null || !ticket.id.equals(pendingReturnId)) return;
            desk.session.markReturned(ticket);
            refresh();
            if (visible.isEmpty()) search.requestFocusInWindow();
            else table.requestFocusInWindow();
            desk.message(ticket.id + " returned. Its garments are available again.", false);
        }));
    }

    private DemoSession.Ticket selected() {
        int row = table.selectedIndex();
        return row < 0 || row >= visible.size() ? null : visible.get(row);
    }

    private void clearReturnPrompt() {
        if (pendingReturnId != null) desk.message(" ", false);
        pendingReturnId = null;
    }

    private void showDetails() {
        DemoSession.Ticket ticket = selected();
        detailCards.show(details, ticket == null ? "empty" : "ticket");
        if (ticket == null) return;
        ticketTitle.setText(ticket.id + "  ·  " + ticket.status());
        person.setText(ticket.customer.toString());
        person.setToolTipText(ticket.customer.toString());
        garments.showItems(ticket.garments);
        due.setText(ticket.quote.due().toString());
        returned.setText(ticket.isOpen() ? "—" : ticket.returnedOn().toString());
        total.setText(Ui.money(ticket.quote.total()));
        mark.setText(ticket.isOpen() ? "Mark returned" : "Return recorded");
        mark.setEnabled(ticket.isOpen());
        returnCards.show(returnArea, ticket.id.equals(pendingReturnId) ? "confirm" : "mark");
    }

    void reveal(String id) {
        search.setText("");
        status.setSelectedIndex(0);
        refresh();
        table.select(id);
    }

    @Override void refresh() {
        clearReturnPrompt();
        String filter = (String) status.getSelectedItem();
        visible = desk.session.tickets.stream()
                .filter(t -> "All statuses".equals(filter) || t.status().equals(filter))
                .filter(t -> DemoSession.matches(search.getText(), t.id, t.customer.id(), t.customer.name(),
                        t.customer.phone())).toList();
        table.replace(visible.stream().map(t -> new String[]{t.id, t.customer.name(), t.quote.pickup().toString(),
                t.quote.due().toString(), t.status()}).toList());
        long open = desk.session.tickets.stream().filter(DemoSession.Ticket::isOpen).count();
        summary.setText(open + " open  ·  " + (desk.session.tickets.size() - open) + " returned");
        if (desk.session.tickets.isEmpty()) count.setText("No rentals yet. Confirm a draft to see it here.");
        else count.setText(visible.isEmpty() ? "No matching rentals" : Ui.count(visible.size(), "rental shown", "rentals shown"));
        showDetails();
    }
}
