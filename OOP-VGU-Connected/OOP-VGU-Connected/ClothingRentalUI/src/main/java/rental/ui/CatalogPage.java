package rental.ui;

import rental.api.Models;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

final class CatalogPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("catalog.search");
    private final JCheckBox available = new JCheckBox("In stock only");
    private final Ui.Grid table = new Ui.Grid("catalog.table",
            new String[]{"ID", "Garment", "Category", "Size", "Color", "VND / day", "Stock", "Status"},
            45, 175, 95, 45, 70, 85, 50, 95);
    private final JButton add = Ui.button("Add to rental", "catalog.add", Ui.Style.PRIMARY);
    private final JButton refreshBtn = Ui.button("Refresh", "catalog.refresh", Ui.Style.SECONDARY);
    private final JButton newItemBtn = Ui.button("+ Add garment", "catalog.newItem", Ui.Style.SECONDARY);
    private final JLabel shown = Ui.label(" ", 13, false, Ui.MUTED);
    private final JLabel count = Ui.label(" ", 13, false, Ui.MUTED);
    private final Ui.ItemList draft = new Ui.ItemList("Your draft is empty.");
    private final JLabel subtotal = Ui.label(" ", 22, true, Ui.PINE);
    private List<Models.ClothingItem> visible = List.of();

    CatalogPage(RentalDesk desk) {
        super("Clothing catalog", "Live inventory from PostgreSQL via Backend API.");
        this.desk = desk;
        JPanel filters = Ui.panel(new BorderLayout(14, 0));
        filters.add(Ui.field("Search by ID, garment, category, size or color", search));
        available.setOpaque(false);
        available.setName("catalog.available");
        JPanel filterEnd = Ui.panel(new BorderLayout());
        filterEnd.add(available, BorderLayout.SOUTH);
        filters.add(filterEnd, BorderLayout.EAST);
        main.add(filters, BorderLayout.NORTH);
        main.add(Ui.scroll(table));

        JPanel foot = Ui.panel(new BorderLayout());
        foot.add(Ui.actions(add, refreshBtn, newItemBtn), BorderLayout.WEST);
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

        Ui.onChange(search, this::renderTable);
        available.addActionListener(e -> renderTable());
        table.getSelectionModel().addListSelectionListener(e -> updateAction());
        refreshBtn.addActionListener(e -> refresh());
        newItemBtn.addActionListener(e -> openAddGarmentDialog());

        add.addActionListener(e -> desk.act(() -> {
            Models.ClothingItem item = selected();
            if (item == null) return;
            desk.session.addToDraft(item);
            renderTable();
            desk.updateDraftCount();
            desk.message("#" + item.id() + " " + item.name() + " added to draft.", false);
        }));
        review.addActionListener(e -> desk.open(RentalDesk.Screen.CHECKOUT));
    }

    private Models.ClothingItem selected() {
        int index = table.selectedIndex();
        return index < 0 || index >= visible.size() ? null : visible.get(index);
    }

    private void updateAction() {
        Models.ClothingItem item = selected();
        boolean canAdd = item != null && item.active() && item.stockQuantity() > 0;
        add.setText(desk.session.inDraft(item) ? "Add +1 more" : "Add to rental");
        add.setEnabled(canAdd);
        newItemBtn.setVisible(desk.session.isAdmin());
    }

    private void renderTable() {
        AppSession session = desk.session;
        visible = session.catalog.stream()
                .filter(item -> !available.isSelected() || (item.active() && item.stockQuantity() > 0))
                .filter(item -> AppSession.matches(search.getText(),
                        Long.toString(item.id()), item.name(),
                        session.categoryName(item.categoryId()), item.size(), item.color()))
                .toList();

        table.replace(visible.stream().map(item -> new String[]{
                Long.toString(item.id()),
                item.name(),
                session.categoryName(item.categoryId()),
                item.size(),
                item.color(),
                Ui.money(item.rentalPrice()).replace(" VND", ""),
                Integer.toString(item.stockQuantity()),
                (item.active() && item.stockQuantity() > 0) ? "Available" : "Out of stock"
        }).toList());

        long free = session.catalog.stream().filter(i -> i.active() && i.stockQuantity() > 0).count();
        summary.setText(session.catalog.size() + " garments  ·  " + free + " in stock");
        shown.setText(visible.isEmpty() ? "No matching garments" : visible.size() + " of " + session.catalog.size() + " shown");
        int totalQty = session.draft.stream().mapToInt(Models.DraftLine::quantity).sum();
        count.setText(Ui.count(totalQty, "garment selected", "garments selected"));
        draft.showItems(session.draft.stream()
                .map(line -> new Ui.DisplayItem(
                        line.item().name() + " × " + line.quantity(),
                        "#" + line.item().id() + " · " + line.item().size() + " · " + Ui.money(line.dailySubtotal()) + "/day"))
                .toList());
        subtotal.setText(Ui.money(session.dailySubtotal()));
        updateAction();
    }

    private void openAddGarmentDialog() {
        if (!desk.session.isAdmin()) return;
        JComboBox<Models.Category> catBox = new JComboBox<>(desk.session.categories.toArray(new Models.Category[0]));
        JTextField newCat = Ui.input("admin.newcat");
        JTextField name = Ui.input("admin.name");
        JTextField size = Ui.input("admin.size");
        JTextField color = Ui.input("admin.color");
        JTextField price = Ui.input("admin.price");
        JTextField stock = Ui.input("admin.stock");
        stock.setText("1");

        JPanel form = Ui.stack();
        form.add(Ui.field("Category (existing)", catBox));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Or new category name (optional)", newCat));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Garment name", name));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Size (S, M, L, XL...)", size));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Color", color));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Daily rental price (VND)", price));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.field("Stock quantity", stock));

        int res = JOptionPane.showConfirmDialog(this, form, "Add new garment (Admin)",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        desk.runAsync("Saving new garment...", () -> {
            long catId;
            String customCat = newCat.getText().strip();
            if (!customCat.isEmpty()) {
                Models.Category created = desk.session.api.createCategory(customCat, null);
                catId = created.id();
            } else {
                Models.Category sel = (Models.Category) catBox.getSelectedItem();
                if (sel == null) throw new IllegalArgumentException("Choose or enter a category.");
                catId = sel.id();
            }
            return desk.session.api.createClothing(
                    catId,
                    name.getText().strip(),
                    size.getText().strip(),
                    color.getText().strip(),
                    new BigDecimal(price.getText().strip()),
                    Integer.parseInt(stock.getText().strip())
            );
        }, item -> {
            desk.message("Added #" + item.id() + " " + item.name() + ".", false);
            refresh();
        });
    }

    @Override void refresh() {
        newItemBtn.setVisible(desk.session.isAdmin());
        desk.runAsync("Loading catalog...", () -> {
            List<Models.Category> cats = desk.session.api.categories();
            List<Models.ClothingItem> items = desk.session.api.clothing();
            return new Object[]{cats, items};
        }, data -> {
            @SuppressWarnings("unchecked")
            List<Models.Category> cats = (List<Models.Category>) data[0];
            @SuppressWarnings("unchecked")
            List<Models.ClothingItem> items = (List<Models.ClothingItem>) data[1];
            desk.session.setCatalogData(cats, items);
            renderTable();
            desk.message("Loaded " + items.size() + " garments from database.", false);
        });
    }
}
