package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/** Admin-only approval of staff accounts created at the sign-in window. */
final class StaffPage extends Ui.Page {
    private final RentalDesk desk;
    private final Ui.Grid table = new Ui.Grid("staff.table",
            new String[]{"ID", "Name", "Email", "Role"}, 60, 180, 220, 130);
    private final JButton approve = Ui.button("Approve staff", "staff.approve", Ui.Style.PRIMARY);
    private List<DeskSession.StaffAccount> accounts = List.of();

    StaffPage(RentalDesk desk) {
        super("Staff accounts", "Approve new employees before they can use the rental desk.");
        this.desk = desk;
        main.add(Ui.scroll(table));
        main.add(Ui.actions(approve), BorderLayout.SOUTH);
        side.add(Ui.title("Access", 23, Ui.INK), BorderLayout.NORTH);
        JTextArea help = Ui.note(5);
        help.setText("The first account is ADMIN. Later registrations wait here for approval. "
                + "Approved STAFF can manage customers and rentals; only ADMIN can manage staff and catalog settings.");
        side.add(help);
        table.getSelectionModel().addListSelectionListener(e -> updateAction());
        approve.addActionListener(e -> desk.act(() -> {
            DeskSession.StaffAccount account = selected();
            if (account == null || !"STAFF_PENDING".equals(account.role())) return;
            desk.session.approveStaff(account.id());
            refresh();
            desk.message(account.email() + " can now sign in as STAFF.", false);
        }));
    }

    private DeskSession.StaffAccount selected() {
        int row = table.selectedIndex();
        return row < 0 || row >= accounts.size() ? null : accounts.get(row);
    }

    private void updateAction() {
        DeskSession.StaffAccount account = selected();
        approve.setEnabled(account != null && "STAFF_PENDING".equals(account.role()));
    }

    @Override void refresh() {
        accounts = desk.session.listStaff();
        table.replace(accounts.stream().map(account -> new String[]{
                Long.toString(account.id()), account.name(), account.email(), account.role()
        }).toList());
        long waiting = accounts.stream().filter(account -> "STAFF_PENDING".equals(account.role())).count();
        summary.setText(waiting + " awaiting approval");
        updateAction();
    }
}
