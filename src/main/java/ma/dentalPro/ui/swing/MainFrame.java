package ma.dentalPro.ui.swing;

import javax.swing.JFrame;
import javax.swing.JPanel;
import ma.dentalPro.domain.Utilisateur;

public class MainFrame extends JFrame {

    private Utilisateur utilisateur;

    // Une ligne par écran
    private JPanel creerEcran(String entree) {
        return switch (entree) {
            case "Agenda" -> new RdvPanel(utilisateur);
            default -> new JPanel();
        };
    }
}
