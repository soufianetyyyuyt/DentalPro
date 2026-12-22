package ma.dentalPro.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import ma.dentalPro.domain.Rdv;
import ma.dentalPro.domain.StatutRdv;
import ma.dentalPro.repository.api.RdvRepo;
import ma.dentalPro.service.api.DossierService;
import ma.dentalPro.service.api.RdvService;

public class RdvServiceImpl implements RdvService {

    private static final int DUREE_MIN = 5;
    private static final int DUREE_MAX = 240;
    private static final int MOTIF_MAX = 255;
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final RdvRepo rdvRepo;
    private final DossierService dossierService;

    public RdvServiceImpl(RdvRepo rdvRepo, DossierService dossierService) {
        this.rdvRepo = rdvRepo;
        this.dossierService = dossierService;
    }

    @Override
    public Rdv planifier(Long patientId, LocalDateTime debut, int dureeMinutes, String motif) {
        debut = verifierDebut(debut);
        verifierDuree(dureeMinutes);
        if (motif == null || motif.isBlank()) {
            throw new IllegalArgumentException("Le motif du rendez-vous est obligatoire");
        }
        String libelle = motif.trim();
        if (libelle.length() > MOTIF_MAX) {
            throw new IllegalArgumentException("Le motif est trop long (" + MOTIF_MAX + " caractères maximum)");
        }

        // Le rendez-vous est rattaché au dossier du patient (créé au besoin ; erreur si patient inconnu)
        var dossier = dossierService.dossierDuPatient(patientId);

        verifierCreneauLibre(debut, dureeMinutes);

        return rdvRepo.save(Rdv.builder()
                .dossierId(dossier.getIdDossier())
                .patientId(patientId)
                .dateHeure(debut)
                .dureeMinutes(dureeMinutes)
                .statut(StatutRdv.EN_ATTENTE)
                .motif(libelle)
                .build());
    }

    @Override
    public Rdv confirmer(Long idRdv) {
        var rdv = trouver(idRdv);
        if (rdv.getStatut() != StatutRdv.EN_ATTENTE) {
            throw new IllegalStateException("Seul un rendez-vous en attente peut être confirmé");
        }
        rdv.setStatut(StatutRdv.CONFIRME);
        rdvRepo.update(rdv);
        return rdv;
    }

    @Override
    public Rdv annuler(Long idRdv) {
        var rdv = trouver(idRdv);
        if (rdv.getStatut() == StatutRdv.ANNULE) {
            throw new IllegalStateException("Ce rendez-vous est déjà annulé");
        }
        rdv.setStatut(StatutRdv.ANNULE);
        rdvRepo.update(rdv);
        return rdv;
    }

    @Override
    public Rdv replanifier(Long idRdv, LocalDateTime nouveauDebut) {
        var rdv = trouver(idRdv);
        if (rdv.getStatut() != StatutRdv.ANNULE) {
            throw new IllegalStateException("Seul un rendez-vous annulé peut être replanifié");
        }
        nouveauDebut = verifierDebut(nouveauDebut);
        // Ce rendez-vous est annulé : il n'occupe plus de créneau, donc il ne se gêne pas lui-même
        verifierCreneauLibre(nouveauDebut, rdv.getDureeMinutes());

        rdv.setDateHeure(nouveauDebut);
        rdv.setStatut(StatutRdv.EN_ATTENTE);
        rdvRepo.update(rdv);
        return rdv;
    }

    @Override
    public List<Rdv> lister(LocalDate jour) {
        return listerEntre(jour, jour);
    }

    @Override
    public List<Rdv> listerEntre(LocalDate premierJour, LocalDate dernierJour) {
        if (premierJour == null || dernierJour == null || dernierJour.isBefore(premierJour)) {
            throw new IllegalArgumentException("Période invalide");
        }
        return rdvRepo.findEntre(premierJour.atStartOfDay(), dernierJour.plusDays(1).atStartOfDay());
    }

    // ---------- Règles partagées ----------

    private Rdv trouver(Long idRdv) {
        var rdv = idRdv == null ? null : rdvRepo.findById(idRdv);
        if (rdv == null) {
            throw new IllegalArgumentException("Rendez-vous introuvable");
        }
        return rdv;
    }

    // La date est obligatoire, sans secondes, et pas dans le passé
    private LocalDateTime verifierDebut(LocalDateTime debut) {
        if (debut == null) {
            throw new IllegalArgumentException("La date et l'heure sont obligatoires");
        }
        debut = debut.truncatedTo(ChronoUnit.MINUTES);
        if (debut.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Le rendez-vous ne peut pas être dans le passé");
        }
        return debut;
    }

    private void verifierDuree(int dureeMinutes) {
        if (dureeMinutes < DUREE_MIN || dureeMinutes > DUREE_MAX) {
            throw new IllegalArgumentException(
                    "La durée doit être comprise entre " + DUREE_MIN + " et " + DUREE_MAX + " minutes");
        }
    }

    // Règle principale : aucun rendez-vous non annulé ne doit occuper la même plage
    private void verifierCreneauLibre(LocalDateTime debut, int dureeMinutes) {
        var conflits = rdvRepo.findChevauchants(debut, debut.plusMinutes(dureeMinutes));
        if (!conflits.isEmpty()) {
            Rdv c = conflits.get(0);
            throw new IllegalArgumentException("Ce créneau est déjà occupé : rendez-vous de "
                    + c.getDateHeure().format(HEURE) + " à "
                    + c.getDateHeure().plusMinutes(c.getDureeMinutes()).format(HEURE));
        }
    }
}