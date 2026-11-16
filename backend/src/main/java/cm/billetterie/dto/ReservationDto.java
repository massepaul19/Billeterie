package cm.billetterie.dto;

import java.time.LocalDateTime;

public record ReservationDto(
        Long id,
        Long voyageId,
        String statut,
        Integer montant,
        LocalDateTime expireA) {
}
