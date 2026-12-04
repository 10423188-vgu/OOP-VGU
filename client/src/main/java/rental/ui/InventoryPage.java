package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/** Small admin form for categories and clothing stock. */
final class InventoryPage extends Ui.Page {
    private final RentalDesk desk;
    private final Ui.Grid table = new Ui.Grid("inventory.table",
            new String[]{"ID", "Garment", "Size", "Stock", "VND/day", "Active"},
            65, 200, 65, 65, 100, 75);
    private final JTextField newCategory = Ui.input("inventory.newCategory");
    private final JComboBox<DeskSession.Category> category = new JComboBox<>();
    private final JTextField name = Ui.input("inventory.name");
    private final JTextField size = Ui.input("inventory.size");
    private final JTextField color = Ui.input("inventory.color");
    private final JTextField price = Ui.input("inventory.price");
    private final JTextField stock = Ui.input("inventory.stock");
    private final JCheckBox active = new JCheckBox("Available for rent", true);
    private final JButton save = Ui.button("Add garment", "inventory.save", Ui.Style.PRIMARY);
    private List<DeskSession.InventoryItem> items = List.of();
    private DeskSession.InventoryItem editing;

    InventoryPage(RentalDesk desk) {
        super("Inventory", "Add categories and garments, or update stock and availability.");
        this.desk = desk;
        main.add(Ui.scroll(table));
        JButton addCategory = Ui.button("Add category", "inventory.addCategory", Ui.Style.SECONDARY);
        JPanel categoryRow = Ui.panel(new BorderLayout(8, 0));
        categoryRow.add(newCategory);
        categoryRow.add(addCategory, BorderLayout.EAST);
        main.add(Ui.field("New category", categoryRow), BorderLayout.SOUTH);

        side.add(Ui.title("Garment details", 23, Ui.INK), BorderLayout.NORTH);
        JPanel form = Ui.stack();
        form.add(Ui.field("Category", category));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Name", name));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Size", size));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Color", color));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("VND per day", price));
        form.add(Box.createVerticalStrut(8));
        form.add(Ui.field("Stock quantity", stock));
        form.add(Box.createVerticalStrut(8));
        active.setOpaque(false);
        form.add(active);
        form.add(Box.createVerticalStrut(10));
        JButton clear = Ui.button("New garment", "inventory.clear", Ui.Style.SECONDARY);
        JPanel actions = Ui.actions(save, clear);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(actions);
        side.add(Ui.scroll(form));

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) loadSelected();
        });
        clear.addActionListener(e -> clearForm());
        addCategory.addActionListener(e -> desk.act(() -> {
            if (newCategory.getText().isBlank()) throw new IllegalArgumentException("Enter a category name.");
            desk.session.createCategory(newCategory.getText());
            newCategory.setText("");
            refresh();
            desk.message("Category added.", false);
        }));
        save.addActionListener(e -> desk.act(() -> {
            long daily;
            int quantity;
            try {
                daily = Long.parseLong(price.getText().strip());
                quantity = Integer.parseInt(stock.getText().strip());
            } catch (NumberFormatException error) {
                throw new IllegalArgumentException("Enter whole numbers for price and stock.");
            }
            if (daily < 0 || quantity < 0) throw new IllegalArgumentException("Price and stock cannot be negative.");
            boolean created = editing == null;
            desk.session.saveInventory(editing, (DeskSession.Category) category.getSelectedItem(),
                    name.getText(), size.getText(), color.getText(), daily, quantity, active.isSelected());
            refresh();
            if (created) clearForm();
            desk.message(created ? "Garment added." : "Garment updated.", false);
        }));
    }

    private void loadSelected() {
        int row = table.selectedIndex();
        if (row < 0 || row >= items.size()) return;
        editing = items.get(row);
        for (int i = 0; i < category.getItemCount(); i++) {
            if (category.getItemAt(i).id() == editing.categoryId()) {
                category.setSelectedIndex(i);
                break;
            }
        }
        name.setText(editing.name());
        size.setText(editing.size());
        color.setText(editing.color());
        price.setText(Long.toString(editing.price()));
        stock.setText(Integer.toString(editing.stock()));
        active.setSelected(editing.active());
        save.setText("Save changes");
    }

    private void clearForm() {
        editing = null;
        table.clearSelection();
        name.setText("");
        size.setText("");
        color.setText("");
        price.setText("");
        stock.setText("");
        active.setSelected(true);
        save.setText("Add garment");
        name.requestFocusInWindow();
    }

    @Override void refresh() {
        Long selectedCategory = category.getSelectedItem() instanceof DeskSession.Category chosen
                ? chosen.id() : null;
        category.removeAllItems();
        for (DeskSession.Category value : desk.session.listCategories()) {
            category.addItem(value);
            if (selectedCategory != null && selectedCategory == value.id()) category.setSelectedItem(value);
        }
        items = desk.session.listInventory();
        table.replace(items.stream().map(item -> new String[]{DeskSession.garmentId(item.id()),
                item.name(), item.size(), Integer.toString(item.stock()), Ui.money(item.price()),
                item.active() ? "Yes" : "No"}).toList());
        summary.setText(Ui.count(items.size(), "garment", "garments"));
    }
}
