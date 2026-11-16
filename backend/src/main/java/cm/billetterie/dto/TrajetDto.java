package cm.billetterie.dto;

public record TrajetDto(
        Long id,
        Long gareDepartId,
        Long gareArriveeId,
        Integer dureeEstimeeMin) {
}
