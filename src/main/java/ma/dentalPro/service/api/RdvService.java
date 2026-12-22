package ma.dentalPro.service.api;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import ma.dentalPro.domain.Rdv;

public interface RdvService {

    // Crée un rendez-vous « En attente » ; refuse un créneau occupé
    Rdv planifier(Long patientId, LocalDateTime debut, int dureeMinutes, String motif);

    // En attente → Confirmé
    Rdv confirmer(Long idRdv);

    // En attente ou Confirmé → Annulé (le créneau redevient libre)
    Rdv annuler(Long idRdv);

    // Annulé → En attente, à une nouvelle date (le créneau doit être libre)
    Rdv replanifier(Long idRdv, LocalDateTime nouveauDebut);

    // Rendez-vous d'une journée, triés par heure
    List<Rdv> lister(LocalDate jour);

    // Rendez-vous entre deux jours (les deux inclus), triés par heure
    List<Rdv> listerEntre(LocalDate premierJour, LocalDate dernierJour);
}