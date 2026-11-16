package cm.billetterie.dto;

import java.time.LocalDateTime;

public record VoyageAgenceDto(
        Long id,
        Long trajetId,
        Long vehiculeId,
        LocalDateTime dateHeureDepart,
        Integer prix,
        Integer placesRestantes,
        String statut) {
}
