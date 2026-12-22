package ma.dentalPro.ui.swing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.ToolTipManager;
import ma.dentalPro.domain.Rdv;

// Calendrier d'une semaine (lundi → dimanche), dessiné à la main
public class SemaineCalendrierPanel extends JPanel implements Scrollable {

    private static final int HEURE_DEBUT = 8;       // première heure affichée
    private static final int HEURE_FIN = 18;        // dernière heure affichée
    private static final int HAUTEUR_HEURE = 58;    // pixels par heure
    private static final int LARGEUR_HEURES = 64;   // colonne des heures, à gauche
    private static final int HAUTEUR_ENTETE = 56;   // bandeau des jours, en haut
    private static final String[] JOURS = {"Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim"};
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    // Un rectangle dessiné et le rendez-vous qu'il représente (pour retrouver le clic)
    private record Zone(Rectangle rectangle, Rdv rdv) {}

    private LocalDate lundi = LocalDate.now();
    private List<Rdv> rdvs = new ArrayList<>();
    private Map<Long, String> noms = new HashMap<>();
    private Rdv selection;
    private final List<Zone> zones = new ArrayList<>();
    private final Consumer<Rdv> surSelection;

    public SemaineCalendrierPanel(Consumer<Rdv> surSelection) {
        this.surSelection = surSelection;
        setBackground(Couleurs.CARTE);
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selection = rdvA(e.getX(), e.getY());
                repaint();
                surSelection.accept(selection);   // null si on clique dans le vide
            }
        });
    }

    // Donne au calendrier la semaine à afficher et ses rendez-vous
    public void definir(LocalDate lundi, List<Rdv> rdvs, Map<Long, String> noms) {
        this.lundi = lundi;
        this.rdvs = rdvs;
        this.noms = noms;
        this.selection = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int largeur = getWidth();
        int largeurJour = (largeur - LARGEUR_HEURES) / 7;
        int hauteurGrille = (HEURE_FIN - HEURE_DEBUT) * HAUTEUR_HEURE;
        zones.clear();

        // Bandeau des jours
        g2.setColor(Couleurs.MENTHE);
        g2.fillRect(0, 0, largeur, HAUTEUR_ENTETE);
        LocalDate aujourdhui = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            LocalDate jour = lundi.plusDays(i);
            int centre = LARGEUR_HEURES + i * largeurJour + largeurJour / 2;

            g2.setFont(getFont().deriveFont(Font.PLAIN, 12f));
            g2.setColor(Couleurs.TEXTE2);
            texteCentre(g2, JOURS[i], centre, 20);

            g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
            if (jour.equals(aujourdhui)) {
                g2.setColor(Couleurs.TURQUOISE);
                g2.fillOval(centre - 15, 27, 30, 30 - 2);
                g2.setColor(Color.WHITE);
            } else {
                g2.setColor(Couleurs.TEXTE);
            }
            texteCentre(g2, String.valueOf(jour.getDayOfMonth()), centre, 47);
        }

        // Lignes et étiquettes des heures
        g2.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        for (int h = HEURE_DEBUT; h <= HEURE_FIN; h++) {
            int y = HAUTEUR_ENTETE + (h - HEURE_DEBUT) * HAUTEUR_HEURE;
            g2.setColor(Couleurs.LIGNE);
            g2.drawLine(LARGEUR_HEURES - 6, y, largeur, y);
            if (h < HEURE_FIN) {
                g2.setColor(Couleurs.TEXTE2);
                String etiquette = String.format("%02d:00", h);
                g2.drawString(etiquette, LARGEUR_HEURES - 12 - g2.getFontMetrics().stringWidth(etiquette), y + 13);
            }
        }

        // Lignes verticales entre les jours
        g2.setColor(Couleurs.LIGNE);
        for (int i = 0; i <= 7; i++) {
            int x = LARGEUR_HEURES + i * largeurJour;
            g2.drawLine(x, HAUTEUR_ENTETE, x, HAUTEUR_ENTETE + hauteurGrille);
        }

        // Les rendez-vous
        for (Rdv r : rdvs) {
            dessinerRdv(g2, r, largeurJour);
        }
        g2.dispose();
    }

    private void dessinerRdv(Graphics2D g2, Rdv r, int largeurJour) {
        LocalDateTime debut = r.getDateHeure();
        long indexJour = ChronoUnit.DAYS.between(lundi, debut.toLocalDate());
        if (indexJour < 0 || indexJour > 6) {
            return;   // hors de la semaine affichée
        }

        // Position verticale en minutes depuis l'heure de début du calendrier
        int minutesVisibles = (HEURE_FIN - HEURE_DEBUT) * 60;
        int minutesDebut = debut.getHour() * 60 + debut.getMinute() - HEURE_DEBUT * 60;
        int minutesFin = minutesDebut + r.getDureeMinutes();
        if (minutesFin <= 0 || minutesDebut >= minutesVisibles) {
            return;   // en dehors des heures affichées (08:00 → 18:00)
        }
        minutesDebut = Math.max(0, minutesDebut);
        minutesFin = Math.min(minutesVisibles, minutesFin);

        int x = LARGEUR_HEURES + (int) indexJour * largeurJour + 3;
        int y = HAUTEUR_ENTETE + minutesDebut * HAUTEUR_HEURE / 60 + 1;
        int w = largeurJour - 6;
        int h = Math.max(18, (minutesFin - minutesDebut) * HAUTEUR_HEURE / 60 - 2);

        Color fond;
        Color bord;
        Color texte;
        switch (r.getStatut()) {
            case CONFIRME -> { fond = new Color(0xDEF4E9); bord = new Color(0x2E9E6E); texte = new Color(0x1E7850); }
            case EN_ATTENTE -> { fond = new Color(0xFCEFD6); bord = new Color(0xDC9628); texte = new Color(0xA06414); }
            default -> { fond = new Color(0xFBE4E1); bord = new Color(0xC8463C); texte = new Color(0xB03028); }
        }

        g2.setColor(fond);
        g2.fillRoundRect(x, y, w, h, 8, 8);
        g2.setColor(bord);
        g2.fillRect(x, y + 3, 4, h - 6);   // barre de couleur à gauche

        if (selection != null && selection.getIdRdv().equals(r.getIdRdv())) {
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(Couleurs.TEXTE);
            g2.drawRoundRect(x, y, w, h, 8, 8);
            g2.setStroke(new BasicStroke(1f));
        }

        // Texte, coupé aux bords du bloc
        Graphics2D t = (Graphics2D) g2.create();
        t.clipRect(x, y, w, h);
        t.setColor(texte);
        String nom = noms.getOrDefault(r.getPatientId(), "?");
        if (h < 40) {
            t.setFont(getFont().deriveFont(Font.BOLD, 11f));
            t.drawString(debut.format(HEURE) + " " + nom, x + 10, y + h / 2 + 4);
        } else {
            t.setFont(getFont().deriveFont(Font.PLAIN, 11f));
            t.drawString(debut.format(HEURE) + " · " + r.getDureeMinutes() + " min", x + 10, y + 15);
            t.setFont(getFont().deriveFont(Font.BOLD, 12f));
            t.drawString(nom, x + 10, y + 31);
            if (h >= 58) {
                t.setFont(getFont().deriveFont(Font.PLAIN, 11f));
                t.drawString(r.getMotif(), x + 10, y + 46);
            }
        }
        t.dispose();

        zones.add(new Zone(new Rectangle(x, y, w, h), r));
    }

    // Le rendez-vous dessiné à cet endroit, ou null
    private Rdv rdvA(int x, int y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            if (zones.get(i).rectangle().contains(x, y)) {
                return zones.get(i).rdv();
            }
        }
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Rdv r = rdvA(e.getX(), e.getY());
        if (r == null) {
            return null;
        }
        return "<html><b>" + noms.getOrDefault(r.getPatientId(), "?") + "</b><br>"
                + r.getDateHeure().format(HEURE) + " (" + r.getDureeMinutes() + " min)<br>"
                + r.getMotif() + "</html>";
    }

    private void texteCentre(Graphics2D g2, String texte, int centreX, int baseY) {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(texte, centreX - fm.stringWidth(texte) / 2, baseY);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(900, HAUTEUR_ENTETE + (HEURE_FIN - HEURE_DEBUT) * HAUTEUR_HEURE + 2);
    }

    // ---------- Scrollable : la largeur suit la fenêtre, la hauteur fait défiler ----------

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return 120;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}