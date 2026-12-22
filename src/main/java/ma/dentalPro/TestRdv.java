package ma.dentalPro;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import ma.dentalPro.config.ApplicationContext;
import ma.dentalPro.domain.Patient;
import ma.dentalPro.service.api.PatientService;
import ma.dentalPro.service.api.RdvService;

public class TestRdv {

    public static void main(String[] args) {
        var ctx = ApplicationContext.getInstance();
        var patients = ctx.getBean(PatientService.class);
        var rdvs = ctx.getBean(RdvService.class);

        // Un jour lointain, pour ne pas gêner d'éventuels vrais rendez-vous
        LocalDate jour = LocalDate.now().plusYears(1);

        Long idPatient = null;
        try {
            var p = patients.save(Patient.builder().nom("Test").prenom("Rdv").build());
            final Long id = p.getIdPatient();
            idPatient = id;

            var r1 = rdvs.planifier(id, jour.atTime(9, 0), 30, "Détartrage");
            System.out.println("1. Rendez-vous créé : id=" + r1.getIdRdv() + ", statut=" + r1.getStatut());

            doitEtreRefuse("2. Chevauchement (09:15, 30 min)", () ->
                    rdvs.planifier(id, jour.atTime(9, 15), 30, "Contrôle"));
            doitEtreRefuse("3. Même heure exacte", () ->
                    rdvs.planifier(id, jour.atTime(9, 0), 30, "Contrôle"));
            doitEtreRefuse("4. Commence avant, finit pendant (08:45, 30 min)", () ->
                    rdvs.planifier(id, jour.atTime(8, 45), 30, "Contrôle"));

            var r2 = rdvs.planifier(id, jour.atTime(9, 30), 30, "Contrôle");
            System.out.println("5. Créneau juste après (09:30) accepté : id=" + r2.getIdRdv());

            doitEtreRefuse("6. Dans le passé", () ->
                    rdvs.planifier(id, LocalDateTime.now().minusDays(1), 30, "Contrôle"));
            doitEtreRefuse("7. Durée nulle", () ->
                    rdvs.planifier(id, jour.atTime(11, 0), 0, "Contrôle"));
            doitEtreRefuse("8. Motif vide", () ->
                    rdvs.planifier(id, jour.atTime(11, 0), 30, "   "));
            doitEtreRefuse("9. Patient inexistant", () ->
                    rdvs.planifier(999999L, jour.atTime(11, 0), 30, "Contrôle"));

            var liste = rdvs.lister(jour);
            System.out.println("10. Rendez-vous du jour : " + liste.size());
            liste.forEach(r -> System.out.println("    - " + r.getDateHeure().toLocalTime()
                    + " (" + r.getDureeMinutes() + " min) " + r.getMotif() + " [" + r.getStatut() + "]"));

        } catch (Exception e) {
            System.out.println("ERREUR : " + e.getMessage());
            e.printStackTrace();
        } finally {
            // En supprimant le patient, son dossier et ses rendez-vous disparaissent aussi
            if (idPatient != null) {
                patients.deleteById(idPatient);
                System.out.println("11. Patient supprimé. Rendez-vous restants ce jour-là : "
                        + rdvs.lister(jour).size());
            }
        }
    }

    private static void doitEtreRefuse(String test, Runnable action) {
        try {
            action.run();
            System.out.println(test + " -> PROBLEME : accepté");
        } catch (IllegalArgumentException e) {
            System.out.println(test + " -> refusé (normal) : " + e.getMessage());
        }
    }
}