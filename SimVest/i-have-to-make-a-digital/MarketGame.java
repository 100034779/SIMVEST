import javax.swing.SwingUtilities;

public class MarketGame {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MarketGameApp().start());
    }
}
