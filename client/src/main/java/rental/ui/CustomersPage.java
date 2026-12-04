package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

final class CustomersPage extends Ui.Page {
    private final RentalDesk desk;
    private final JTextField search = Ui.input("customers.search");
    private final JTextField name = Ui.input("customers.name");
    private final JTextField phone = Ui.input("customers.phone");
    private final Ui.Grid table = new Ui.Grid("customers.table",
            new String[]{"Customer ID", "Full name", "Phone number"}, 95, 190, 140);
    private final JButton use = Ui.button("Use for rental", "customers.use", Ui.Style.PRIMARY);
    private final JButton edit = Ui.button("Edit", "customers.edit", Ui.Style.SECONDARY);
    private final JButton delete = Ui.button("Delete", "customers.delete", Ui.Style.SECONDARY);
    private final JLabel matches = Ui.label(" ", 13, false, Ui.MUTED);
    private final JLabel formTitle = Ui.title("Register customer", 23, Ui.INK);
    private final JButton save = Ui.button("Save customer", "customers.save", Ui.Style.SECONDARY);
    private final JButton cancelEdit = Ui.button("Cancel", "customers.cancel", Ui.Style.SECONDARY);
    private List<DeskSession.Customer> visible = List.of();
    /** The customer whose details are in the form, or null when registering a new one. */
    private DeskSession.Customer editing;

    CustomersPage(RentalDesk desk) {
        super("Customers", "Choose, register, edit or delete a customer. Changes are saved to the database.");
        this.desk = desk;
        main.add(Ui.field("Search by customer ID, name or phone", search), BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        JPanel foot = Ui.panel(new BorderLayout());
        delete.setForeground(Ui.RUST);
        foot.add(Ui.actions(use, edit, delete), BorderLayout.WEST);
        foot.add(matches, BorderLayout.EAST);
        main.add(foot, BorderLayout.SOUTH);

        side.add(formTitle, BorderLayout.NORTH);
        JPanel form = Ui.stack();
        form.add(Ui.field("Full name", name));
        form.add(Box.createVerticalStrut(13));
        form.add(Ui.field("Phone number", phone));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.label("10 digits starting with 0, or use +84.", 12, false, Ui.MUTED));
        form.add(Box.createVerticalStrut(17));
        JPanel buttons = Ui.actions(save, cancelEdit);
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(buttons);
        side.add(form);
        cancelEdit.setVisible(false);

        Ui.onChange(search, this::refresh);
        table.getSelectionModel().addListSelectionListener(e -> updateActions());
        save.addActionListener(e -> saveCustomer());
        phone.addActionListener(e -> saveCustomer());
        cancelEdit.addActionListener(e -> {
            stopEditing();
            desk.message("Edit cancelled. No changes were saved.", false);
        });
        edit.addActionListener(e -> startEditing());
        delete.addActionListener(e -> deleteCustomer());
        use.addActionListener(e -> {
            DeskSession.Customer customer = selected();
            if (customer == null) return;
            desk.session.draftCustomer = customer;
            desk.open(RentalDesk.Screen.CHECKOUT);
            desk.message(customer.id() + " selected for the current rental.", false);
        });
    }

    private DeskSession.Customer selected() {
        int row = table.selectedIndex();
        return row < 0 || row >= visible.size() ? null : visible.get(row);
    }

    private void updateActions() {
        boolean chosen = selected() != null;
        use.setEnabled(chosen);
        edit.setEnabled(chosen);
        delete.setEnabled(chosen);
    }

    private void startEditing() {
        DeskSession.Customer customer = selected();
        if (customer == null) return;
        editing = customer;
        name.setText(customer.name());
        phone.setText(customer.phone());
        formTitle.setText("Edit " + customer.id());
        save.setText("Save changes");
        cancelEdit.setVisible(true);
        name.requestFocusInWindow();
        name.selectAll();
        desk.message("Editing " + customer.id() + ". Change the details, then choose Save changes.", false);
    }

    private void stopEditing() {
        editing = null;
        name.setText("");
        phone.setText("");
        formTitle.setText("Register customer");
        save.setText("Save customer");
        cancelEdit.setVisible(false);
    }

    private void saveCustomer() {
        desk.act(() -> {
            boolean updating = editing != null;
            DeskSession.Customer customer = updating
                    ? desk.session.updateCustomer(editing, name.getText(), phone.getText())
                    : desk.session.registerCustomer(name.getText(), phone.getText());
            stopEditing();
            search.setText("");
            refresh();
            table.select(customer.id());
            use.requestFocusInWindow();
            desk.message(updating ? "Saved changes to " + customer.id() + "."
                    : "Saved " + customer.id() + ". Choose Use for rental to continue.", false);
        });
    }

    private void deleteCustomer() {
        DeskSession.Customer customer = selected();
        if (customer == null) return;
        int answer = JOptionPane.showConfirmDialog(this,
                "Delete " + customer.id() + " · " + customer.name() + "?\nThis cannot be undone.",
                "Delete customer", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        desk.act(() -> {
            desk.session.deleteCustomer(customer);
            if (editing != null && editing.key() == customer.key()) stopEditing();
            refresh();
            desk.message("Deleted " + customer.id() + ".", false);
        });
    }

    @Override void refresh() {
        if (editing != null && desk.session.findCustomer(editing.key()) == null) stopEditing();
        visible = desk.session.customers.stream()
                .filter(c -> DeskSession.matches(search.getText(), c.id(), c.name(), c.phone())).toList();
        table.replace(visible.stream().map(c -> new String[]{c.id(), c.name(), c.phone()}).toList());
        updateActions();
        summary.setText(Ui.count(desk.session.customers.size(), "registered customer", "registered customers"));
        matches.setText(visible.isEmpty() ? "No matching customers" : visible.size() + " shown");
    }
}
