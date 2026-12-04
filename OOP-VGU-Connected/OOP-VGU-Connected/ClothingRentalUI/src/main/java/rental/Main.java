package rental;

import rental.ui.RentalDesk;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

public final class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            RentalDesk.installTheme();
            JFrame window = new JFrame("Clothing Rental System");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setContentPane(new RentalDesk());
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setMinimumSize(new Dimension(Math.min(920, screen.width), Math.min(620, screen.height)));
            window.setSize(Math.min(1160, screen.width), Math.min(710, screen.height));
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
