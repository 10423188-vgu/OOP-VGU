package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Admin form for simple percentage discount codes. */
final class DiscountPage extends Ui.Page {
    private final RentalDesk desk;
    private final Ui.Grid table = new Ui.Grid("discounts.table",
            new String[]{"Code", "%", "Expires", "Active"}, 140, 65, 120, 75);
    private final JTextField code = Ui.input("discounts.code");
    private final JTextField percent = Ui.input("discounts.percent");
    private final JTextField expiry = Ui.input("discounts.expiry");
    private final JCheckBox active = new JCheckBox("Active", true);
    private final JButton save = Ui.button("Add code", "discounts.save", Ui.Style.PRIMARY);
    private List<DeskSession.Discount> discounts = List.of();
    private DeskSession.Discount editing;

    DiscountPage(RentalDesk desk) {
        super("Discount codes", "Create or update percentage discounts for new rentals.");
        this.desk = desk;
        main.add(Ui.scroll(table));
        side.add(Ui.title("Code details", 23, Ui.INK), BorderLayout.NORTH);
        JPanel form = Ui.stack();
        form.add(Ui.field("Code", code));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("Percent (0–100)", percent));
        form.add(Box.createVerticalStrut(10));
        form.add(Ui.field("Expiry (YYYY-MM-DD)", expiry));
        form.add(Box.createVerticalStrut(10));
        active.setOpaque(false);
        form.add(active);
        form.add(Box.createVerticalStrut(10));
        JButton clear = Ui.button("New code", "discounts.clear", Ui.Style.SECONDARY);
        JPanel actions = Ui.actions(save, clear);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(actions);
        side.add(form);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) loadSelected();
        });
        clear.addActionListener(e -> clearForm());
        save.addActionListener(e -> desk.act(() -> {
            BigDecimal value;
            LocalDate date;
            try {
                value = new BigDecimal(percent.getText().strip());
                date = LocalDate.parse(expiry.getText().strip());
            } catch (NumberFormatException | DateTimeParseException error) {
                throw new IllegalArgumentException("Enter a valid percent and expiry date.");
            }
            boolean created = editing == null;
            desk.session.saveDiscount(editing, code.getText(), value, date, active.isSelected());
            refresh();
            if (created) clearForm();
            desk.message(created ? "Discount code added." : "Discount code updated.", false);
        }));
    }

    private void loadSelected() {
        int row = table.selectedIndex();
        if (row < 0 || row >= discounts.size()) return;
        editing = discounts.get(row);
        code.setText(editing.code());
        code.setEditable(false);
        percent.setText(editing.percent().toPlainString());
        expiry.setText(editing.expiry().toString());
        active.setSelected(editing.active());
        save.setText("Save changes");
    }

    private void clearForm() {
        editing = null;
        table.clearSelection();
        code.setText("");
        code.setEditable(true);
        percent.setText("");
        expiry.setText("");
        active.setSelected(true);
        save.setText("Add code");
    }

    @Override void refresh() {
        discounts = desk.session.listDiscounts();
        table.replace(discounts.stream().map(item -> new String[]{item.code(),
                item.percent().toPlainString(), item.expiry().toString(),
                item.active() ? "Yes" : "No"}).toList());
        summary.setText(Ui.count(discounts.size(), "code", "codes"));
    }
}
