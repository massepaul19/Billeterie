package cm.billetterie.dto;

public record ReservationRequete(
        Long voyageId,
        String nom,
        String prenom,
        String telephone,
        String email) {
}
