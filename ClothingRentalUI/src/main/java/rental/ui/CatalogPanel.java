package rental.ui;

import rental.controller.ApiException;
import rental.controller.RentalController;
import rental.model.Category;
import rental.model.ClothingItem;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;

public class CatalogPanel extends JPanel {
    private RentalController controller;
    private MainFrame mainFrame;

    private JTextField searchField;
    private JComboBox<Category> categoryCombo;
    private JCheckBox inStockCheck;
    private DefaultTableModel tableModel;
    private JTable table;
    private JTextField qtyField;
    private JButton addCategoryBtn;
    private JButton addClothingBtn;

    private ArrayList<ClothingItem> displayedItems;

    public CatalogPanel(RentalController controller, MainFrame mainFrame) {
        this.controller = controller;
        this.mainFrame = mainFrame;
        this.displayedItems = new ArrayList<ClothingItem>();

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(createFilterPanel(), BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
        add(createBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel createFilterPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 5));

        panel.add(new JLabel("Keyword:"));
        searchField = new JTextField(15);
        panel.add(searchField);

        panel.add(new JLabel("Category:"));
        categoryCombo = new JComboBox<Category>();
        panel.add(categoryCombo);

        inStockCheck = new JCheckBox("In stock only");
        panel.add(inStockCheck);

        JButton searchBtn = new JButton("Search");
        searchBtn.addActionListener(e -> applyFilter());
        panel.add(searchBtn);

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> mainFrame.refreshAll());
        panel.add(refreshBtn);

        return panel;
    }

    private JScrollPane createTablePanel() {
        String[] columns = {"ID", "Name", "Category", "Size", "Color", "Price ($)", "Stock"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        return new JScrollPane(table);
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 5));
        leftPanel.add(new JLabel("Quantity:"));
        qtyField = new JTextField("1", 4);
        leftPanel.add(qtyField);

        JButton addToCartBtn = new JButton("Add to Cart");
        addToCartBtn.addActionListener(e -> addSelectedToCart());
        leftPanel.add(addToCartBtn);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        addCategoryBtn = new JButton("Add Category (Admin)");
        addCategoryBtn.addActionListener(e -> showAddCategoryDialog());
        rightPanel.add(addCategoryBtn);

        addClothingBtn = new JButton("Add Clothing (Admin)");
        addClothingBtn.addActionListener(e -> showAddClothingDialog());
        rightPanel.add(addClothingBtn);

        panel.add(leftPanel, BorderLayout.WEST);
        panel.add(rightPanel, BorderLayout.EAST);
        return panel;
    }

    public void reloadData() {
        Category selected = (Category) categoryCombo.getSelectedItem();
        long selectedId = (selected != null) ? selected.getId() : 0;

        categoryCombo.removeAllItems();
        categoryCombo.addItem(new Category(0, "All Categories", ""));
        for (Category c : controller.getCategories()) {
            categoryCombo.addItem(c);
        }

        for (int i = 0; i < categoryCombo.getItemCount(); i++) {
            if (categoryCombo.getItemAt(i).getId() == selectedId) {
                categoryCombo.setSelectedIndex(i);
                break;
            }
        }

        boolean isAdmin = controller.isAdmin();
        addCategoryBtn.setVisible(isAdmin);
        addClothingBtn.setVisible(isAdmin);

        applyFilter();
    }

    private void applyFilter() {
        String keyword = searchField.getText();
        Category cat = (Category) categoryCombo.getSelectedItem();
        long catId = (cat != null) ? cat.getId() : 0;
        boolean onlyInStock = inStockCheck.isSelected();

        displayedItems = controller.filterClothing(keyword, catId, onlyInStock);
        tableModel.setRowCount(0);

        for (ClothingItem item : displayedItems) {
            Object[] row = {
                item.getId(),
                item.getName(),
                controller.getCategoryName(item.getCategoryId()),
                item.getSize(),
                item.getColor(),
                String.format("%.2f", item.getRentalPrice()),
                item.getStockQuantity()
            };
            tableModel.addRow(row);
        }
    }

    private void addSelectedToCart() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedItems.size()) {
            JOptionPane.showMessageDialog(this, "Please select a clothing item from the table.",
                    "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int qty;
        try {
            qty = Integer.parseInt(qtyField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Quantity must be a valid integer.",
                    "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ClothingItem item = displayedItems.get(row);
        try {
            controller.addToCart(item, qty);
            JOptionPane.showMessageDialog(this, "Added " + qty + " x " + item.getName() + " to cart.");
            mainFrame.refreshTabsOnly();
        } catch (ApiException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showAddCategoryDialog() {
        JTextField nameField = new JTextField();
        JTextField descField = new JTextField();

        JPanel form = new JPanel(new GridLayout(2, 2, 6, 6));
        form.add(new JLabel("Category Name:"));
        form.add(nameField);
        form.add(new JLabel("Description:"));
        form.add(descField);

        int res = JOptionPane.showConfirmDialog(this, form, "Add Category", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Category name is required.");
                return;
            }
            try {
                controller.createCategory(name, descField.getText().trim());
                reloadData();
                JOptionPane.showMessageDialog(this, "Category created!");
            } catch (ApiException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showAddClothingDialog() {
        ArrayList<Category> cats = controller.getCategories();
        if (cats.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please create a category first.");
            return;
        }

        JComboBox<Category> catBox = new JComboBox<Category>();
        for (Category c : cats) {
            catBox.addItem(c);
        }
        JTextField nameField = new JTextField();
        JTextField sizeField = new JTextField("M");
        JTextField colorField = new JTextField("Black");
        JTextField priceField = new JTextField("25.00");
        JTextField stockField = new JTextField("5");

        JPanel form = new JPanel(new GridLayout(6, 2, 6, 6));
        form.add(new JLabel("Category:"));
        form.add(catBox);
        form.add(new JLabel("Name:"));
        form.add(nameField);
        form.add(new JLabel("Size:"));
        form.add(sizeField);
        form.add(new JLabel("Color:"));
        form.add(colorField);
        form.add(new JLabel("Rental Price:"));
        form.add(priceField);
        form.add(new JLabel("Stock Quantity:"));
        form.add(stockField);

        int res = JOptionPane.showConfirmDialog(this, form, "Add Clothing Item", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            try {
                Category selectedCat = (Category) catBox.getSelectedItem();
                String name = nameField.getText().trim();
                String size = sizeField.getText().trim();
                String color = colorField.getText().trim();
                double price = Double.parseDouble(priceField.getText().trim());
                int stock = Integer.parseInt(stockField.getText().trim());

                controller.createClothingItem(selectedCat.getId(), name, size, color, price, stock);
                reloadData();
                JOptionPane.showMessageDialog(this, "Clothing item added!");
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Price and Stock must be valid numbers.");
            } catch (ApiException ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
