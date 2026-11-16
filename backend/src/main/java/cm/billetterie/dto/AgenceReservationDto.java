package cm.billetterie.dto;

import java.time.LocalDateTime;

public record AgenceReservationDto(
        Long id,
        Long voyageId,
        Integer montant,
        Integer commission,
        String statut,
        LocalDateTime expireA,
        LocalDateTime creeLe,
        Client client,
        Billet billet) {

    public record Client(Long id, String nom, String prenom, String telephone, String email) {
    }

    public record Billet(String code, String statut) {
    }
}
