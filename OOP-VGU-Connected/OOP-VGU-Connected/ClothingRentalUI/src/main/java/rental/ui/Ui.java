package rental.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class Ui {
    static final Color PAPER = new Color(247, 247, 242);
    static final Color WHITE = Color.WHITE;
    static final Color INK = new Color(29, 44, 38);
    static final Color MUTED = new Color(79, 97, 86);
    static final Color PINE = new Color(28, 65, 51);
    static final Color GREEN = new Color(36, 94, 68);
    static final Color PALE = new Color(223, 239, 222);
    static final Color LINE = new Color(211, 220, 210);
    static final Color RUST = new Color(148, 64, 35);
    static final Color AMBER = new Color(166, 102, 18);
    static final Color TINT = new Color(241, 245, 237);
    private static final String SANS = fontFamily("Inter", "Segoe UI", Font.SANS_SERIF);
    private static final String SERIF = fontFamily("Spectral", "Georgia", Font.SERIF);

    private static String fontFamily(String first, String next, String fallback) {
        List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        if (fonts.contains(first)) return first;
        return fonts.contains(next) ? next : fallback;
    }

    static Font font(int size, boolean bold) {
        return new Font(SANS, bold ? Font.BOLD : Font.PLAIN, size);
    }

    static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setFont(font(size, bold));
        label.setForeground(color);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    static JLabel title(String text, int size, Color color) {
        JLabel label = label(text, size, false, color);
        label.setFont(new Font(SERIF, Font.PLAIN, size));
        return label;
    }

    static Border pad(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(top, left, bottom, right);
    }

    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JPanel card() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), pad(16, 18, 16, 18)));
        return panel;
    }

    static JPanel stack() {
        JPanel stack = panel(null);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        return stack;
    }

    static JPanel actions(JComponent... controls) {
        JPanel result = panel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        for (JComponent control : controls) {
            if (result.getComponentCount() > 0) result.add(Box.createHorizontalStrut(9));
            result.add(control);
        }
        return result;
    }

    static JPanel field(String caption, JComponent control) {
        JPanel panel = panel(new BorderLayout(0, 5));
        JLabel label = label(caption, 13, true, INK);
        label.setLabelFor(control);
        control.getAccessibleContext().setAccessibleName(caption);
        panel.add(label, BorderLayout.NORTH);
        panel.add(control);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
        return panel;
    }

    static JTextField input(String name) {
        JTextField input = new JTextField(12);
        input.setName(name);
        input.setFont(font(14, false));
        input.setForeground(INK);
        input.setCaretColor(GREEN);
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(158, 174, 161)), pad(7, 9, 7, 9)));
        return input;
    }

    static JPasswordField passwordInput(String name) {
        JPasswordField input = new JPasswordField(12);
        input.setName(name);
        input.setFont(font(14, false));
        input.setForeground(INK);
        input.setCaretColor(GREEN);
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(158, 174, 161)), pad(7, 9, 7, 9)));
        return input;
    }

    static JTextArea note(int rows) {
        JTextArea text = new JTextArea(rows, 1);
        text.setEditable(false);
        text.setFocusable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setFont(font(13, false));
        text.setForeground(MUTED);
        return text;
    }

    static void onChange(JTextField input, Runnable action) {
        input.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { action.run(); }
            public void removeUpdate(DocumentEvent e) { action.run(); }
            public void changedUpdate(DocumentEvent e) { action.run(); }
        });
    }

    static String money(BigDecimal amount) {
        if (amount == null) return "0 VND";
        return NumberFormat.getNumberInstance(Locale.US).format(amount.setScale(0, java.math.RoundingMode.HALF_UP)) + " VND";
    }

    static String money(long amount) {
        return NumberFormat.getIntegerInstance(Locale.US).format(amount) + " VND";
    }

    static String count(long n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    enum Style { PRIMARY, SECONDARY, NAV }

    static JButton button(String text, String name, Style style) {
        JButton button = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = style == Style.PRIMARY ? GREEN : WHITE;
                Color stroke = style == Style.PRIMARY ? GREEN : LINE.darker();
                if (style == Style.NAV) {
                    fill = isSelected() ? PALE : PINE;
                    stroke = fill;
                }
                if (getModel().isRollover() && isEnabled() && !isSelected()) fill = fill.darker();
                if (!isEnabled()) { fill = TINT; stroke = LINE; }
                int w = getWidth() - 1, h = getHeight() - 1;
                g.setColor(fill);
                g.fillRoundRect(0, 0, w, h, 12, 12);
                g.setColor(stroke);
                g.drawRoundRect(0, 0, w, h, 12, 12);
                if (hasFocus()) {
                    g.setColor(style == Style.PRIMARY || (style == Style.NAV && !isSelected()) ? PALE : GREEN);
                    g.setStroke(new BasicStroke(1.5f));
                    g.drawRoundRect(3, 3, w - 6, h - 6, 9, 9);
                }
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setName(name);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setBorder(pad(9, 15, 9, 15));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFont(font(14, true));
        button.setForeground(style == Style.SECONDARY ? GREEN : WHITE);
        return button;
    }

    static final class Grid extends JTable {
        private final DefaultTableModel rows;

        Grid(String name, String[] headings, int... widths) {
            super(new DefaultTableModel(headings, 0) {
                @Override public boolean isCellEditable(int row, int column) { return false; }
            });
            rows = (DefaultTableModel) getModel();
            setName(name);
            getAccessibleContext().setAccessibleName(name.replace('.', ' '));
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            setRowHeight(40);
            setShowGrid(false);
            setIntercellSpacing(new Dimension(0, 0));
            setFillsViewportHeight(true);
            setBackground(WHITE);
            getTableHeader().setReorderingAllowed(false);
            getTableHeader().setPreferredSize(new Dimension(1, 32));
            DefaultTableCellRenderer header = new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object value,
                        boolean selected, boolean focus, int row, int col) {
                    super.getTableCellRendererComponent(t, value, false, false, row, col);
                    setBackground(TINT);
                    setForeground(MUTED);
                    setFont(font(12, true));
                    setBorder(pad(0, 8, 0, 6));
                    return this;
                }
            };
            getTableHeader().setDefaultRenderer(header);
            for (int col = 0; col < widths.length; col++) getColumnModel().getColumn(col).setPreferredWidth(widths[col]);
            setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                { putClientProperty("html.disable", Boolean.TRUE); }
                @Override public Component getTableCellRendererComponent(JTable t, Object value,
                        boolean selected, boolean focus, int row, int col) {
                    super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                    String heading = getColumnName(col);
                    String content = String.valueOf(value);
                    boolean status = heading.equals("Status");
                    setFont(font(13, status || heading.equals("Garment")));
                    Color statusColor = switch (content) {
                        case "Out of stock", "CANCELLED" -> RUST;
                        case "PENDING" -> AMBER;
                        case "COMPLETED", "Returned" -> MUTED;
                        default -> GREEN;
                    };
                    setForeground(status ? statusColor : INK);
                    setBackground(selected ? PALE : (row % 2 == 0 ? WHITE : new Color(248, 249, 246)));
                    setBorder(pad(0, 8, 0, 6));
                    setText(status ? "●  " + content : content);
                    setToolTipText(content);
                    return this;
                }
            });
        }

        int selectedIndex() { return getSelectedRow(); }

        String selectedId() {
            return selectedIndex() < 0 ? null : getValueAt(selectedIndex(), 0).toString();
        }

        void replace(List<String[]> values) {
            String previous = selectedId();
            rows.setRowCount(0);
            for (String[] value : values) rows.addRow(value);
            if (!select(previous) && !values.isEmpty()) setRowSelectionInterval(0, 0);
        }

        boolean select(String id) {
            for (int row = 0; row < getRowCount(); row++) {
                if (getValueAt(row, 0).toString().equals(id)) {
                    setRowSelectionInterval(row, row);
                    scrollRectToVisible(getCellRect(row, 0, true));
                    return true;
                }
            }
            return false;
        }
    }

    static JScrollPane scroll(JComponent content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createLineBorder(LINE));
        pane.getViewport().setBackground(WHITE);
        pane.setMinimumSize(new Dimension(60, 38));
        return pane;
    }

    record DisplayItem(String title, String subtitle) { }

    static final class ItemList extends JPanel {
        private final CardLayout cards = new CardLayout();
        private final JList<DisplayItem> items = new JList<>();

        ItemList(String emptyMessage) {
            setLayout(cards);
            setOpaque(false);
            items.setFocusable(false);
            items.setFixedCellHeight(53);
            items.setBackground(WHITE);
            items.setCellRenderer((list, item, index, selected, focus) -> {
                JPanel row = panel(new GridLayout(2, 1, 0, 2));
                row.setBorder(pad(5, 7, 5, 4));
                row.add(label(item.title(), 14, true, INK));
                row.add(label(item.subtitle(), 12, false, MUTED));
                return row;
            });
            add(scroll(items), "list");
            JLabel empty = label(emptyMessage, 13, false, MUTED);
            empty.setVerticalAlignment(SwingConstants.TOP);
            add(empty, "empty");
        }

        void showItems(List<DisplayItem> list) {
            items.setListData(list.toArray(new DisplayItem[0]));
            cards.show(this, list.isEmpty() ? "empty" : "list");
        }
    }

    static JPanel metric(String caption, JLabel value) {
        JPanel row = panel(new BorderLayout(8, 0));
        row.add(label(caption, 13, false, MUTED), BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    static JPanel totalBox(String caption, JLabel total) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setBackground(TINT);
        box.setBorder(pad(10, 14, 10, 14));
        box.add(label(caption, 12, true, MUTED), BorderLayout.NORTH);
        box.add(total);
        return box;
    }

    static abstract class Page extends JPanel {
        final JPanel main = card();
        final JPanel side = card();
        final JLabel summary = label(" ", 13, true, GREEN);

        Page(String title, String hint) {
            super(new BorderLayout(0, 15));
            setBackground(PAPER);
            setBorder(pad(18, 24, 18, 24));
            JPanel header = panel(new BorderLayout(12, 0));
            JPanel words = panel(new BorderLayout(0, 3));
            words.add(title(title, 32, INK), BorderLayout.NORTH);
            words.add(label(hint, 14, false, MUTED));
            header.add(words);
            header.add(summary, BorderLayout.EAST);
            add(header, BorderLayout.NORTH);
            JPanel columns = panel(new BorderLayout(16, 0));
            side.setPreferredSize(new Dimension(300, 1));
            columns.add(main);
            columns.add(side, BorderLayout.EAST);
            add(columns);
        }

        abstract void refresh();
    }
}
