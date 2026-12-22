package ma.dentalPro.ui.swing;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import ma.dentalPro.config.ApplicationContext;
import ma.dentalPro.domain.Patient;
import ma.dentalPro.domain.Rdv;
import ma.dentalPro.domain.Role;
import ma.dentalPro.domain.StatutRdv;
import ma.dentalPro.domain.Utilisateur;
import ma.dentalPro.service.api.PatientService;
import ma.dentalPro.service.api.RdvService;

public class RdvPanel extends JPanel {

    private enum Vue { LISTE, SEMAINE }

    private static final DateTimeFormatter FORMAT_JOUR =
            DateTimeFormatter.ofPattern("EEEE d MMMM uuuu", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_DATE_LONGUE =
            DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH);
    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter SAISIE_HEURE = DateTimeFormatter.ofPattern("H:mm");

    private final RdvService rdvService =
            ApplicationContext.getInstance().getBean(RdvService.class);
    private final PatientService patientService =
            ApplicationContext.getInstance().getBean(PatientService.class);

    private final boolean secretaire;   // la secrétaire gère l'agenda, le médecin le consulte
    private LocalDate jour = LocalDate.now();
    private Vue vue = Vue.LISTE;

    private final DefaultTableModel modele = new DefaultTableModel(
            new String[]{"Heure", "Durée", "Patient", "Motif", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int ligne, int colonne) {
            return false;
        }
    };
    private final JTable table = new JTable(modele);
    private final SemaineCalendrierPanel calendrier;
    private final CardLayout cartes = new CardLayout();
    private final JPanel zoneVues = new JPanel(cartes);

    private final JLabel titreJour = new JLabel(" ");
    private final JLabel compteur = new JLabel(" ");
    private final JLabel message = new JLabel(" ");

    // Les rendez-vous affichés, et celui que l'utilisateur a choisi (liste ou calendrier)
    private List<Rdv> affiches = new ArrayList<>();
    private Rdv choisi;

    private JButton boutonListe;
    private JButton boutonSemaine;
    private JButton boutonConfirmer;
    private JButton boutonAnnuler;
    private JButton boutonReplanifier;

    public RdvPanel(Utilisateur utilisateur) {
        this.secretaire = utilisateur.getRole() == Role.SECRETAIRE;

        setLayout(new BorderLayout(0, 12));
        setBackground(Couleurs.FOND);
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        add(creerHaut(), BorderLayout.NORTH);

        // Vue « liste du jour »
        table.setRowHeight(32);
        table.setSelectionBackground(Couleurs.MENTHE);
        table.setSelectionForeground(Couleurs.TEXTE);
        table.getTableHeader().setBackground(Couleurs.MENTHE);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        table.getColumnModel().getColumn(0).setMaxWidth(80);
        table.getColumnModel().getColumn(1).setMaxWidth(100);
        table.getColumnModel().getColumn(4).setCellRenderer(new RenduStatut());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && vue == Vue.LISTE) {
                int ligne = table.getSelectedRow();
                choisi = ligne >= 0 && ligne < affiches.size() ? affiches.get(ligne) : null;
                majBoutons();
            }
        });
        JScrollPane defilementListe = new JScrollPane(table);
        defilementListe.getViewport().setBackground(Couleurs.CARTE);

        // Vue « semaine »
        calendrier = new SemaineCalendrierPanel(rdv -> {
            choisi = rdv;
            majBoutons();
            message.setText(" ");
        });
        JScrollPane defilementSemaine = new JScrollPane(calendrier);
        defilementSemaine.getVerticalScrollBar().setUnitIncrement(16);
        defilementSemaine.getViewport().setBackground(Couleurs.CARTE);

        zoneVues.add(defilementListe, "liste");
        zoneVues.add(defilementSemaine, "semaine");
        add(zoneVues, BorderLayout.CENTER);

        add(creerBas(), BorderLayout.SOUTH);
        majStyleVues();
        charger();
    }

    private JPanel creerHaut() {
        JPanel haut = new JPanel(new BorderLayout(0, 12));
        haut.setOpaque(false);

        JPanel ligneTitre = new JPanel(new BorderLayout());
        ligneTitre.setOpaque(false);
        JLabel titre = new JLabel("Agenda");
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 24f));
        titre.setForeground(Couleurs.TEXTE);
        ligneTitre.add(titre, BorderLayout.WEST);
        if (secretaire) {
            JButton nouveau = bouton("Nouveau rendez-vous", Couleurs.TURQUOISE);
            nouveau.addActionListener(e -> nouveau());
            ligneTitre.add(nouveau, BorderLayout.EAST);
        }
        haut.add(ligneTitre, BorderLayout.NORTH);

        // Navigation : ‹ Aujourd'hui › et titre de la période
        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        navigation.setOpaque(false);
        JButton precedent = bouton("‹", Couleurs.BLEU_NUIT);
        precedent.addActionListener(e -> changerJour(jour.minusDays(pas())));
        JButton aujourdhui = bouton("Aujourd'hui", Couleurs.BLEU_NUIT);
        aujourdhui.addActionListener(e -> changerJour(LocalDate.now()));
        JButton suivant = bouton("›", Couleurs.BLEU_NUIT);
        suivant.addActionListener(e -> changerJour(jour.plusDays(pas())));
        titreJour.setFont(titreJour.getFont().deriveFont(Font.BOLD, 16f));
        titreJour.setForeground(Couleurs.TEXTE);
        compteur.setForeground(Couleurs.TEXTE2);
        navigation.add(precedent);
        navigation.add(aujourdhui);
        navigation.add(suivant);
        navigation.add(titreJour);
        navigation.add(compteur);

        // Choix de la vue
        JPanel vues = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        vues.setOpaque(false);
        boutonListe = bouton("Liste du jour", Couleurs.TURQUOISE);
        boutonListe.addActionListener(e -> changerVue(Vue.LISTE));
        boutonSemaine = bouton("Semaine", Couleurs.ARDOISE);
        boutonSemaine.addActionListener(e -> changerVue(Vue.SEMAINE));
        vues.add(boutonListe);
        vues.add(boutonSemaine);

        JPanel ligneNavigation = new JPanel(new BorderLayout());
        ligneNavigation.setOpaque(false);
        ligneNavigation.add(navigation, BorderLayout.WEST);
        ligneNavigation.add(vues, BorderLayout.EAST);
        haut.add(ligneNavigation, BorderLayout.SOUTH);
        return haut;
    }

    private JPanel creerBas() {
        JPanel bas = new JPanel(new BorderLayout(0, 8));
        bas.setOpaque(false);

        if (secretaire) {
            JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            boutons.setOpaque(false);

            boutonConfirmer = bouton("Confirmer", Couleurs.TURQUOISE);
            boutonConfirmer.addActionListener(e -> agir(rdvService::confirmer, "Rendez-vous confirmé"));

            boutonAnnuler = bouton("Annuler le rendez-vous", Couleurs.ERREUR);
            boutonAnnuler.addActionListener(e -> annuler());

            boutonReplanifier = bouton("Replanifier", Couleurs.BLEU_NUIT);
            boutonReplanifier.addActionListener(e -> replanifier());

            boutons.add(boutonConfirmer);
            boutons.add(boutonAnnuler);
            boutons.add(boutonReplanifier);
            bas.add(boutons, BorderLayout.NORTH);
            majBoutons();
        }
        bas.add(message, BorderLayout.SOUTH);
        return bas;
    }

    // ---------- Navigation et vues ----------

    // Nombre de jours sautés par ‹ et › : un jour en liste, une semaine en calendrier
    private int pas() {
        return vue == Vue.SEMAINE ? 7 : 1;
    }

    private LocalDate lundiDe(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private void changerJour(LocalDate nouveauJour) {
        jour = nouveauJour;
        message.setText(" ");
        charger();
    }

    private void changerVue(Vue nouvelle) {
        vue = nouvelle;
        cartes.show(zoneVues, nouvelle == Vue.LISTE ? "liste" : "semaine");
        majStyleVues();
        message.setText(" ");
        charger();
    }

    private void majStyleVues() {
        boutonListe.setBackground(vue == Vue.LISTE ? Couleurs.TURQUOISE : Couleurs.ARDOISE);
        boutonSemaine.setBackground(vue == Vue.SEMAINE ? Couleurs.TURQUOISE : Couleurs.ARDOISE);
    }

    private String titrePeriode() {
        if (vue == Vue.LISTE) {
            String texte = jour.format(FORMAT_JOUR);
            return texte.substring(0, 1).toUpperCase() + texte.substring(1);
        }
        LocalDate lundi = lundiDe(jour);
        LocalDate dimanche = lundi.plusDays(6);
        if (lundi.getMonth() == dimanche.getMonth()) {
            return "Semaine du " + lundi.getDayOfMonth() + " au " + dimanche.format(FORMAT_DATE_LONGUE);
        }
        return "Semaine du " + lundi.format(FORMAT_DATE_LONGUE) + " au " + dimanche.format(FORMAT_DATE_LONGUE);
    }

    // ---------- Chargement ----------

    // Relit les rendez-vous de la période dans la base et met à jour la vue active
    private void charger() {
        try {
            choisi = null;
            Map<Long, Patient> patients = new HashMap<>();
            for (Patient p : patientService.getPatientsSortedByName()) {
                patients.put(p.getIdPatient(), p);
            }

            if (vue == Vue.LISTE) {
                affiches = rdvService.lister(jour);
                modele.setRowCount(0);
                for (Rdv r : affiches) {
                    Patient p = patients.get(r.getPatientId());
                    modele.addRow(new Object[]{
                            r.getDateHeure().format(FORMAT_HEURE),
                            r.getDureeMinutes() + " min",
                            p == null ? "?" : p.getPrenom() + " " + p.getNom(),
                            r.getMotif(),
                            libelleStatut(r)});
                }
            } else {
                LocalDate lundi = lundiDe(jour);
                affiches = rdvService.listerEntre(lundi, lundi.plusDays(6));
                // Noms courts pour tenir dans les blocs : « Amina B. »
                Map<Long, String> noms = new HashMap<>();
                for (Patient p : patients.values()) {
                    noms.put(p.getIdPatient(), p.getPrenom() + " " + p.getNom().substring(0, 1) + ".");
                }
                calendrier.definir(lundi, affiches, noms);
            }

            titreJour.setText(titrePeriode());
            compteur.setText("   " + affiches.size() + " rendez-vous");
            majBoutons();
        } catch (RuntimeException e) {
            afficher("Erreur technique : " + e.getMessage(), true);
        }
    }

    // Active chaque bouton seulement quand l'action est permise pour le rendez-vous choisi
    private void majBoutons() {
        if (!secretaire) {
            return;
        }
        Rdv r = choisi;
        boutonConfirmer.setEnabled(r != null && r.getStatut() == StatutRdv.EN_ATTENTE);
        boutonAnnuler.setEnabled(r != null && r.getStatut() != StatutRdv.ANNULE);
        boutonReplanifier.setEnabled(r != null && r.getStatut() == StatutRdv.ANNULE);
    }

    // ---------- Actions ----------

    private void nouveau() {
        var dialogue = new RdvDialog(SwingUtilities.getWindowAncestor(this), jour);
        dialogue.setVisible(true);   // attend la fermeture du formulaire
        if (dialogue.estEnregistre()) {
            charger();
            afficher("Rendez-vous enregistré (statut : en attente)", false);
        }
    }

    // Applique une action du service (ici : confirmer) au rendez-vous choisi
    private void agir(Function<Long, Rdv> action, String succes) {
        Rdv r = choisi;
        if (r == null) {
            afficher("Sélectionnez d'abord un rendez-vous", true);
            return;
        }
        try {
            action.apply(r.getIdRdv());
            charger();
            afficher(succes, false);
        } catch (IllegalArgumentException | IllegalStateException e) {
            afficher(e.getMessage(), true);
        } catch (RuntimeException e) {
            afficher("Erreur technique : " + e.getMessage(), true);
        }
    }

    private void annuler() {
        Rdv r = choisi;
        if (r == null) {
            afficher("Sélectionnez d'abord un rendez-vous", true);
            return;
        }
        int reponse = JOptionPane.showConfirmDialog(this,
                "Annuler le rendez-vous de " + r.getDateHeure().format(FORMAT_HEURE) + " ?",
                "Confirmation", JOptionPane.YES_NO_OPTION);
        if (reponse == JOptionPane.YES_OPTION) {
            agir(rdvService::annuler, "Rendez-vous annulé : le créneau est libre");
        }
    }

    private void replanifier() {
        Rdv r = choisi;
        if (r == null) {
            afficher("Sélectionnez d'abord un rendez-vous", true);
            return;
        }

        JTextField champDate = new JTextField(r.getDateHeure().toLocalDate().format(PatientDialog.FORMAT), 12);
        JTextField champHeure = new JTextField(r.getDateHeure().toLocalTime().format(FORMAT_HEURE), 8);
        JPanel saisie = new JPanel(new GridLayout(0, 1, 0, 6));
        saisie.add(new JLabel("Nouvelle date (jj/mm/aaaa)"));
        saisie.add(champDate);
        saisie.add(new JLabel("Nouvelle heure (hh:mm)"));
        saisie.add(champHeure);

        int reponse = JOptionPane.showConfirmDialog(this, saisie, "Replanifier le rendez-vous",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (reponse != JOptionPane.OK_OPTION) {
            return;
        }

        LocalDate date;
        LocalTime heure;
        try {
            date = LocalDate.parse(champDate.getText().trim(), PatientDialog.FORMAT);
        } catch (DateTimeParseException e) {
            afficher("Date invalide : utilisez jj/mm/aaaa (exemple 25/12/2026)", true);
            return;
        }
        try {
            heure = LocalTime.parse(champHeure.getText().trim(), SAISIE_HEURE);
        } catch (DateTimeParseException e) {
            afficher("Heure invalide : utilisez hh:mm (exemple 09:30)", true);
            return;
        }

        try {
            rdvService.replanifier(r.getIdRdv(), date.atTime(heure));   // le service valide
            jour = date;   // on affiche la période du nouveau rendez-vous
            charger();
            afficher("Rendez-vous replanifié (statut : en attente)", false);
        } catch (IllegalArgumentException | IllegalStateException e) {
            afficher(e.getMessage(), true);
        } catch (RuntimeException e) {
            afficher("Erreur technique : " + e.getMessage(), true);
        }
    }

    // ---------- Petits outils ----------

    private String libelleStatut(Rdv r) {
        return switch (r.getStatut()) {
            case EN_ATTENTE -> "En attente";
            case CONFIRME -> "Confirmé";
            case ANNULE -> "Annulé";
        };
    }

    private void afficher(String texte, boolean erreur) {
        message.setForeground(erreur ? Couleurs.TEXTE_ERREUR : Couleurs.SUCCES);
        message.setText("<html>" + texte + "</html>");
    }

    private JButton bouton(String texte, Color fond) {
        JButton b = new JButton(texte);
        b.setBackground(fond);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        return b;
    }

    // Colore le texte de la colonne Statut selon la valeur (couleurs de la charte)
    private static class RenduStatut extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object valeur,
                                                       boolean selectionne, boolean focus, int ligne, int colonne) {
            Component c = super.getTableCellRendererComponent(t, valeur, selectionne, focus, ligne, colonne);
            setFont(getFont().deriveFont(Font.BOLD));
            String texte = String.valueOf(valeur);
            if (!selectionne) {
                setForeground(switch (texte) {
                    case "Confirmé" -> Couleurs.SUCCES;
                    case "En attente" -> Couleurs.ATTENTE;
                    default -> Couleurs.TEXTE_ERREUR;
                });
            }
            return c;
        }
    }
}