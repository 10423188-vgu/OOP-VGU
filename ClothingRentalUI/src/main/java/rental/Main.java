package rental;

import rental.controller.RentalController;
import rental.ui.MainFrame;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        String baseUrl = "http://127.0.0.1:8080";
        if (args.length > 0 && args[0] != null && !args[0].trim().isEmpty()) {
            baseUrl = args[0].trim();
        }

        final String serverUrl = baseUrl;
        SwingUtilities.invokeLater(() -> {
            RentalController controller = new RentalController(serverUrl);
            MainFrame frame = new MainFrame(controller);
            frame.setVisible(true);
        });
    }
}
