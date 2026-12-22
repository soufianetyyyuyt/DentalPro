package ma.dentalPro.domain;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @AllArgsConstructor
@NoArgsConstructor @Builder
public class Rdv {
    private Long idRdv;
    private Long dossierId;
    private Long patientId;          // déduit du dossier, utile pour afficher le nom du patient
    private LocalDateTime dateHeure;
    private Integer dureeMinutes;
    private StatutRdv statut;
    private String motif;
}