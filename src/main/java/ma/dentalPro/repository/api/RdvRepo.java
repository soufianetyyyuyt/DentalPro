package ma.dentalPro.repository.api;

import java.time.LocalDateTime;
import java.util.List;
import ma.dentalPro.domain.Rdv;

public interface RdvRepo extends CrudRepo<Rdv, Long> {

    // Rendez-vous commençant entre debut (inclus) et fin (exclu), triés par heure
    List<Rdv> findEntre(LocalDateTime debut, LocalDateTime fin);

    // Rendez-vous non annulés qui occupent une partie de la plage debut → fin
    List<Rdv> findChevauchants(LocalDateTime debut, LocalDateTime fin);
}