package cm.billetterie.dto;

import java.time.LocalDateTime;

public record VoyageAgenceRequete(
        Long trajetId,
        Long vehiculeId,
        LocalDateTime dateHeureDepart,
        Integer prix) {
}
