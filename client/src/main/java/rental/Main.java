package rental;

import rental.ui.RentalDesk;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public final class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            RentalDesk.installTheme();
            RentalDesk desk = RentalDesk.signIn();
            if (desk == null) {
                System.exit(0);
                return;
            }
            JFrame window = new JFrame("Clothing Rental System");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent e) { desk.signOut(); }
            });
            window.setContentPane(desk);
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setMinimumSize(new Dimension(Math.min(920, screen.width), Math.min(620, screen.height)));
            window.setSize(Math.min(1160, screen.width), Math.min(710, screen.height));
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
