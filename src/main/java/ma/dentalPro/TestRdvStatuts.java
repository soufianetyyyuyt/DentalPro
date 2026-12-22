package ma.dentalPro;

import java.time.LocalDate;
import java.time.LocalDateTime;
import ma.dentalPro.config.ApplicationContext;
import ma.dentalPro.domain.Patient;
import ma.dentalPro.service.api.PatientService;
import ma.dentalPro.service.api.RdvService;

public class TestRdvStatuts {

    public static void main(String[] args) {
        var ctx = ApplicationContext.getInstance();
        var patients = ctx.getBean(PatientService.class);
        var rdvs = ctx.getBean(RdvService.class);

        LocalDate jour = LocalDate.now().plusYears(1);

        Long idPatient = null;
        try {
            var p = patients.save(Patient.builder().nom("Test").prenom("Statuts").build());
            idPatient = p.getIdPatient();
            final Long id = idPatient;

            var r1 = rdvs.planifier(id, jour.atTime(9, 0), 30, "Détartrage");
            final Long idR1 = r1.getIdRdv();
            System.out.println("1. Créé : statut=" + r1.getStatut());

            System.out.println("2. Après confirmation : " + rdvs.confirmer(idR1).getStatut());
            doitEtreRefuse("3. Confirmer deux fois", () -> rdvs.confirmer(idR1));
            doitEtreRefuse("4. Replanifier un rendez-vous confirmé",
                    () -> rdvs.replanifier(idR1, jour.atTime(10, 0)));

            System.out.println("5. Après annulation : " + rdvs.annuler(idR1).getStatut());
            doitEtreRefuse("6. Annuler deux fois", () -> rdvs.annuler(idR1));
            doitEtreRefuse("7. Confirmer un rendez-vous annulé", () -> rdvs.confirmer(idR1));

            var r2 = rdvs.planifier(id, jour.atTime(9, 0), 30, "Contrôle");
            System.out.println("8. Créneau libéré par l'annulation, réutilisé : id=" + r2.getIdRdv());

            doitEtreRefuse("9. Replanifier sur un créneau occupé (09:15)",
                    () -> rdvs.replanifier(idR1, jour.atTime(9, 15)));
            doitEtreRefuse("10. Replanifier dans le passé",
                    () -> rdvs.replanifier(idR1, LocalDateTime.now().minusDays(1)));

            var replanifie = rdvs.replanifier(idR1, jour.atTime(10, 0));
            System.out.println("11. Replanifié à " + replanifie.getDateHeure().toLocalTime()
                    + ", statut=" + replanifie.getStatut());

            doitEtreRefuse("12. Rendez-vous inexistant", () -> rdvs.confirmer(999999L));

        } catch (Exception e) {
            System.out.println("ERREUR : " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (idPatient != null) {
                patients.deleteById(idPatient);
                System.out.println("13. Patient supprimé. Rendez-vous restants ce jour-là : "
                        + rdvs.lister(jour).size());
            }
        }
    }

    private static void doitEtreRefuse(String test, Runnable action) {
        try {
            action.run();
            System.out.println(test + " -> PROBLEME : accepté");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println(test + " -> refusé (normal) : " + e.getMessage());
        }
    }
}