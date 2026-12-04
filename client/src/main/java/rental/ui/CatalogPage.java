package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

final class CatalogPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("catalog.search");
    private final JCheckBox available = new JCheckBox("Available only");
    private final Ui.Grid table = new Ui.Grid("catalog.table",
            new String[]{"Item ID", "Garment", "Category", "Size", "VND / day", "Status"},
            61, 192, 87, 42, 83, 100);
    private final JButton add = Ui.button("Add to rental", "catalog.add", Ui.Style.PRIMARY);
    private final JLabel shown = Ui.label(" ", 13, false, Ui.MUTED);
    private final JLabel count = Ui.label(" ", 13, false, Ui.MUTED);
    private final Ui.ItemList draft = new Ui.ItemList("Your draft is empty.");
    private final JLabel subtotal = Ui.label(" ", 22, true, Ui.PINE);
    private List<DeskSession.Garment> visible = List.of();

    CatalogPage(RentalDesk desk) {
        super("Clothing catalog", "Select a garment to add it to the current rental.");
        this.desk = desk;
        JPanel filters = Ui.panel(new BorderLayout(14, 0));
        filters.add(Ui.field("Search by item ID, garment, category or size", search));
        available.setOpaque(false);
        available.setName("catalog.available");
        JPanel filterEnd = Ui.panel(new BorderLayout());
        filterEnd.add(available, BorderLayout.SOUTH);
        filters.add(filterEnd, BorderLayout.EAST);
        main.add(filters, BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        JPanel foot = Ui.panel(new BorderLayout());
        foot.add(add, BorderLayout.WEST);
        foot.add(shown, BorderLayout.EAST);
        main.add(foot, BorderLayout.SOUTH);

        JPanel sideHead = Ui.panel(new BorderLayout(0, 4));
        sideHead.add(Ui.title("Current draft", 23, Ui.INK), BorderLayout.NORTH);
        sideHead.add(count);
        side.add(sideHead, BorderLayout.NORTH);
        side.add(draft);
        JPanel bottom = Ui.panel(new BorderLayout(0, 9));
        bottom.add(Ui.totalBox("Daily subtotal", subtotal));
        JButton review = Ui.button("Review rental", "catalog.review", Ui.Style.SECONDARY);
        bottom.add(review, BorderLayout.SOUTH);
        side.add(bottom, BorderLayout.SOUTH);

        Ui.onChange(search, this::refresh);
        available.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> updateAction());
        add.addActionListener(e -> desk.act(() -> {
            DeskSession.Garment garment = selected();
            if (garment == null) return;
            desk.session.addToDraft(garment);
            refresh();
            desk.updateDraftCount();
            desk.message(garment.id() + " added to the draft.", false);
        }));
        review.addActionListener(e -> desk.open(RentalDesk.Screen.CHECKOUT));
    }

    private DeskSession.Garment selected() {
        int index = table.selectedIndex();
        return index < 0 || index >= visible.size() ? null : visible.get(index);
    }

    private void updateAction() {
        DeskSession.Garment garment = selected();
        boolean inDraft = desk.session.inDraft(garment);
        add.setText(inDraft ? "In current draft" : "Add to rental");
        add.setEnabled(garment != null && !inDraft && desk.session.isAvailable(garment));
    }

    @Override void refresh() {
        DeskSession session = desk.session;
        visible = session.catalog.stream()
                .filter(item -> !available.isSelected() || session.isAvailable(item))
                .filter(item -> DeskSession.matches(search.getText(), item.id(), item.name(), item.category(), item.size()))
                .toList();
        table.replace(visible.stream().map(item -> new String[]{item.id(), item.name(), item.category(),
                item.size(), String.format(java.util.Locale.US, "%,d", item.dailyRate()),
                session.isAvailable(item) ? "Available" : "Rented"}).toList());
        long free = session.catalog.stream().filter(session::isAvailable).count();
        summary.setText(session.catalog.size() + " garments  ·  " + free + " available");
        if (session.catalog.isEmpty()) shown.setText("No garments yet. Ask an admin to add them in Inventory.");
        else shown.setText(visible.isEmpty() ? "No matching garments" : visible.size() + " of " + session.catalog.size() + " shown");
        count.setText(Ui.count(session.draft.size(), "garment selected", "garments selected"));
        draft.showItems(session.draft);
        subtotal.setText(Ui.money(session.dailySubtotal()));
        updateAction();
    }
}
