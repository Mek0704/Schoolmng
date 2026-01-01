package okulyonetimiapp;

import javax.swing.SwingUtilities;

public class OkulYonetimiApp {

    public static void main(String[] args) {
        // Look & Feel istersen burada ayarlayabilirsin (Nimbus vs.)
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info :
                    javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ex) {
            // Boş geçebiliriz, default L&F kullanır
            ex.printStackTrace();
        }

        // Uygulamanın giriş noktası: 3'lü portal seçimi yapan ekran
        SwingUtilities.invokeLater(() -> {
            new StartFrame().setVisible(true);
        });
    }
}
