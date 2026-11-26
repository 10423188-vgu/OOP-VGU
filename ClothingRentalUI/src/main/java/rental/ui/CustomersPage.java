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
    private final JLabel matches = Ui.label(" ", 13, false, Ui.MUTED);
    private List<DemoSession.Customer> visible = List.of();

    CustomersPage(RentalDesk desk) {
        super("Customers", "Choose a registered customer or create a profile for this session.");
        this.desk = desk;
        main.add(Ui.field("Search by customer ID, name or phone", search), BorderLayout.NORTH);
        main.add(Ui.scroll(table));
        JPanel foot = Ui.panel(new BorderLayout());
        foot.add(use, BorderLayout.WEST);
        foot.add(matches, BorderLayout.EAST);
        main.add(foot, BorderLayout.SOUTH);

        side.add(Ui.title("Register customer", 23, Ui.INK), BorderLayout.NORTH);
        JPanel form = Ui.stack();
        form.add(Ui.field("Full name", name));
        form.add(Box.createVerticalStrut(13));
        form.add(Ui.field("Phone number", phone));
        form.add(Box.createVerticalStrut(6));
        form.add(Ui.label("10 digits starting with 0, or use +84.", 12, false, Ui.MUTED));
        form.add(Box.createVerticalStrut(17));
        JButton save = Ui.button("Save customer", "customers.save", Ui.Style.SECONDARY);
        save.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(save);
        side.add(form);
        Ui.onChange(search, this::refresh);
        table.getSelectionModel().addListSelectionListener(e -> use.setEnabled(table.selectedIndex() >= 0));
        save.addActionListener(e -> saveCustomer());
        phone.addActionListener(e -> saveCustomer());
        use.addActionListener(e -> {
            int row = table.selectedIndex();
            if (row < 0) return;
            DemoSession.Customer customer = visible.get(row);
            desk.session.draftCustomer = customer;
            desk.open(RentalDesk.Screen.CHECKOUT);
            desk.message(customer.id() + " selected for the current rental.", false);
        });
    }

    private void saveCustomer() {
        desk.act(() -> {
            DemoSession.Customer customer = desk.session.register(name.getText(), phone.getText());
            name.setText("");
            phone.setText("");
            search.setText("");
            refresh();
            table.select(customer.id());
            use.requestFocusInWindow();
            desk.message("Saved " + customer.id() + ". Choose Use for rental to continue.", false);
        });
    }

    @Override void refresh() {
        visible = desk.session.customers.stream()
                .filter(c -> DemoSession.matches(search.getText(), c.id(), c.name(), c.phone())).toList();
        table.replace(visible.stream().map(c -> new String[]{c.id(), c.name(), c.phone()}).toList());
        use.setEnabled(table.selectedIndex() >= 0);
        summary.setText(Ui.count(desk.session.customers.size(), "registered customer", "registered customers"));
        matches.setText(visible.isEmpty() ? "No matching customers" : visible.size() + " shown");
    }
}
