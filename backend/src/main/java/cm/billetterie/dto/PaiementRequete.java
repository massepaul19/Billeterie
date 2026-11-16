package cm.billetterie.dto;

public record PaiementRequete(
        Long reservationId,
        String fournisseur,
        String operateur,
        String telephonePaiement) {
}
