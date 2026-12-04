package rental.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.util.EnumMap;

public final class RentalDesk extends JPanel {
    enum Screen {
        CATALOG("Catalog"), CUSTOMERS("Customers"), CHECKOUT("New rental"),
        LEDGER("Rental ledger"), INVENTORY("Inventory"), DISCOUNTS("Discounts"), STAFF("Staff");
        final String label;
        Screen(String label) { this.label = label; }
    }

    private final ApiClient api;
    final DeskSession session;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final EnumMap<Screen, Ui.Page> pages = new EnumMap<>(Screen.class);
    private final EnumMap<Screen, JButton> buttons = new EnumMap<>(Screen.class);
    private final JLabel notice = Ui.label(" ", 13, false, Ui.GREEN);
    private final LedgerPage ledger;

    public static void installTheme() {
        UIManager.put("Label.font", Ui.font(14, false));
        UIManager.put("ComboBox.font", Ui.font(14, false));
        UIManager.put("ComboBox.background", Ui.WHITE);
        UIManager.put("ComboBox.selectionBackground", Ui.GREEN);
        UIManager.put("ComboBox.selectionForeground", Ui.WHITE);
        UIManager.put("CheckBox.font", Ui.font(13, false));
        UIManager.put("CheckBox.foreground", Ui.INK);
        UIManager.put("Button.disabledText", Ui.MUTED);
        UIManager.put("ToolTip.font", Ui.font(13, false));
    }

    /** Asks staff to sign in with an admin account. Returns null when they quit instead. */
    public static RentalDesk signIn() {
        ApiClient api = LoginDialog.signIn();
        return api == null ? null : new RentalDesk(api);
    }

    /** Ends the server session when the window closes. */
    public void signOut() {
        api.logout();
    }

    private RentalDesk(ApiClient api) {
        super(new BorderLayout());
        this.api = api;
        this.session = new DeskSession(api);
        add(navigation(), BorderLayout.NORTH);
        pages.put(Screen.CATALOG, new CatalogPage(this));
        pages.put(Screen.CUSTOMERS, new CustomersPage(this));
        pages.put(Screen.CHECKOUT, new CheckoutPage(this));
        pages.put(Screen.INVENTORY, new InventoryPage(this));
        pages.put(Screen.DISCOUNTS, new DiscountPage(this));
        pages.put(Screen.STAFF, new StaffPage(this));
        ledger = new LedgerPage(this);
        pages.put(Screen.LEDGER, ledger);
        pages.forEach((screen, page) -> content.add(page, screen.name()));
        add(content);

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setBackground(Ui.WHITE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.LINE), Ui.pad(8, 24, 8, 24)));
        notice.setName("desk.notice");
        footer.add(notice);
        footer.add(Ui.label("Signed in as " + api.signedInAs() + " · " + api.baseUrl(), 12, false, Ui.MUTED),
                BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        open(Screen.CATALOG);
    }

    private JPanel navigation() {
        JPanel bar = new JPanel(new BorderLayout(20, 0));
        bar.setBackground(Ui.PINE);
        bar.setBorder(Ui.pad(16, 24, 16, 24));
        JLabel brand = Ui.title("Rental desk", 27, Ui.WHITE);
        brand.setIcon(new Hanger());
        brand.setIconTextGap(12);
        bar.add(brand, BorderLayout.WEST);
        JPanel links = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        for (Screen screen : Screen.values()) {
            if ((screen == Screen.STAFF || screen == Screen.INVENTORY || screen == Screen.DISCOUNTS)
                    && !api.isAdmin()) continue;
            JButton button = Ui.button(screen.label, "nav." + screen.name(), Ui.Style.NAV);
            button.addActionListener(e -> open(screen));
            buttons.put(screen, button);
            links.add(button);
        }
        bar.add(links, BorderLayout.EAST);
        return bar;
    }

    /** Shows a screen with fresh data from the backend. */
    void open(Screen screen) {
        notice.setText(" ");
        try {
            session.reload();
        } catch (RuntimeException ex) {
            show(screen);
            message("Could not load data: " + ex.getMessage(), true);
            return;
        }
        show(screen);
    }

    private void show(Screen screen) {
        for (Screen other : Screen.values()) {
            JButton link = buttons.get(other);
            if (link == null) continue;
            link.setSelected(other == screen);
            link.setForeground(other == screen ? Ui.PINE : Ui.WHITE);
            link.repaint();
        }
        pages.get(screen).refresh();
        cards.show(content, screen.name());
        updateDraftCount();
        buttons.get(screen).requestFocusInWindow();
    }

    void updateDraftCount() {
        int count = session.draft.size();
        buttons.get(Screen.CHECKOUT).setText(count == 0 ? "New rental" : "New rental (" + count + ")");
    }

    void showTicket(String id) {
        // The session has just been reloaded by the action that created the ticket.
        notice.setText(" ");
        show(Screen.LEDGER);
        ledger.reveal(id);
    }

    /** Runs a staff action and shows validation or backend errors in the footer. */
    void act(Runnable action) {
        Cursor previous = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException | ApiClient.ApiException ex) {
            message(ex.getMessage(), true);
        } finally {
            setCursor(previous);
        }
    }

    void message(String text, boolean error) {
        notice.setText(text);
        notice.setForeground(error ? Ui.RUST : Ui.GREEN);
        notice.getAccessibleContext().setAccessibleDescription(text);
    }

    private static final class Hanger implements Icon {
        public int getIconWidth() { return 33; }
        public int getIconHeight() { return 30; }
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Ui.PALE);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D outline = new Path2D.Double();
            outline.moveTo(13, 8);
            outline.curveTo(13, 2, 22, 3, 20, 8);
            outline.curveTo(19, 10, 17, 10, 17, 13);
            outline.lineTo(30, 22);
            outline.quadTo(33, 25, 28, 25);
            outline.lineTo(4, 25);
            outline.quadTo(0, 25, 3, 22);
            outline.lineTo(17, 13);
            g.draw(outline);
            g.dispose();
        }
    }
}
