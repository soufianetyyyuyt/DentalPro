package ma.dentalPro.ui.swing;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import ma.dentalPro.config.ApplicationContext;
import ma.dentalPro.domain.Patient;
import ma.dentalPro.service.api.PatientService;
import ma.dentalPro.service.api.RdvService;

// Fenêtre de saisie d'un nouveau rendez-vous
public class RdvDialog extends JDialog {

    // Un patient dans la liste déroulante : on affiche le nom, on garde l'id
    private record ChoixPatient(Long id, String libelle) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("H:mm");
    private static final String[] LIBELLES_DUREE = {"15 minutes", "30 minutes", "45 minutes", "1 heure", "1 h 30"};
    private static final int[] DUREES = {15, 30, 45, 60, 90};

    private final RdvService rdvService =
            ApplicationContext.getInstance().getBean(RdvService.class);

    private final JComboBox<ChoixPatient> choixPatient = new JComboBox<>();
    private final JTextField champDate = new JTextField(22);
    private final JTextField champHeure = new JTextField(22);
    private final JComboBox<String> choixDuree = new JComboBox<>(LIBELLES_DUREE);
    private final JTextField champMotif = new JTextField(22);
    private final JLabel message = new JLabel(" ");
    private boolean enregistre = false;

    public RdvDialog(Window parent, LocalDate jourParDefaut) {
        super(parent, "Nouveau rendez-vous", Dialog.ModalityType.APPLICATION_MODAL);

        PatientService patientService = ApplicationContext.getInstance().getBean(PatientService.class);
        for (Patient p : patientService.getPatientsSortedByName()) {
            choixPatient.addItem(new ChoixPatient(p.getIdPatient(), p.getPrenom() + " " + p.getNom()));
        }
        choixDuree.setSelectedIndex(1);   // 30 minutes par défaut
        champDate.setText(jourParDefaut.format(PatientDialog.FORMAT));
        champHeure.setText("09:00");

        JPanel contenu = new JPanel();
        contenu.setLayout(new BoxLayout(contenu, BoxLayout.Y_AXIS));
        contenu.setBackground(Couleurs.CARTE);
        contenu.setBorder(BorderFactory.createEmptyBorder(20, 24, 16, 24));

        ajouter(contenu, "Patient *", choixPatient);
        ajouter(contenu, "Date (jj/mm/aaaa) *", champDate);
        ajouter(contenu, "Heure (hh:mm) *", champHeure);
        ajouter(contenu, "Durée", choixDuree);
        ajouter(contenu, "Motif *", champMotif);

        message.setForeground(Couleurs.TEXTE_ERREUR);
        message.setAlignmentX(Component.LEFT_ALIGNMENT);
        contenu.add(message);
        contenu.add(Box.createVerticalStrut(8));

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        boutons.setOpaque(false);
        boutons.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton annuler = new JButton("Annuler");
        annuler.addActionListener(e -> dispose());
        JButton valider = new JButton("Enregistrer");
        valider.setBackground(Couleurs.TURQUOISE);
        valider.setForeground(Color.WHITE);
        valider.setOpaque(true);
        valider.setBorderPainted(false);
        valider.setFocusPainted(false);
        valider.addActionListener(e -> enregistrer());
        boutons.add(annuler);
        boutons.add(valider);
        contenu.add(boutons);

        setContentPane(contenu);
        getRootPane().setDefaultButton(valider);   // la touche Entrée enregistre
        pack();
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    public boolean estEnregistre() {
        return enregistre;
    }

    private void enregistrer() {
        message.setText(" ");

        ChoixPatient patient = (ChoixPatient) choixPatient.getSelectedItem();
        if (patient == null) {
            erreur("Aucun patient : créez d'abord un patient");
            return;
        }

        LocalDate date;
        try {
            date = LocalDate.parse(champDate.getText().trim(), PatientDialog.FORMAT);
        } catch (DateTimeParseException e) {
            erreur("Date invalide : utilisez jj/mm/aaaa (exemple 25/12/2026)");
            return;
        }

        LocalTime heure;
        try {
            heure = LocalTime.parse(champHeure.getText().trim(), FORMAT_HEURE);
        } catch (DateTimeParseException e) {
            erreur("Heure invalide : utilisez hh:mm (exemple 09:30)");
            return;
        }

        try {
            rdvService.planifier(patient.id(), date.atTime(heure),
                    DUREES[choixDuree.getSelectedIndex()], champMotif.getText());   // le service valide
            enregistre = true;
            dispose();
        } catch (IllegalArgumentException | IllegalStateException e) {
            erreur(e.getMessage());   // créneau occupé, passé... : le formulaire reste ouvert
        } catch (RuntimeException e) {
            erreur("Erreur technique : " + e.getMessage());
        }
    }

    private void erreur(String texte) {
        message.setText("<html>" + texte + "</html>");
        pack();
    }

    private void ajouter(JPanel parent, String libelle, JComponent champ) {
        JLabel etiquette = new JLabel(libelle);
        etiquette.setForeground(Couleurs.TEXTE2);
        etiquette.setAlignmentX(Component.LEFT_ALIGNMENT);
        etiquette.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        parent.add(etiquette);

        champ.setAlignmentX(Component.LEFT_ALIGNMENT);
        champ.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        parent.add(champ);
        parent.add(Box.createVerticalStrut(10));
    }
}