package cm.billetterie.dto;

public record TrajetRequete(
        Long gareDepartId,
        Long gareArriveeId,
        Integer dureeEstimeeMin) {
}
