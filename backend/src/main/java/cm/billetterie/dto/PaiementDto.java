package cm.billetterie.dto;

public record PaiementDto(
        Long id,
        String statut,
        String reference,
        String reservationStatut,
        String codeBillet) {
}
