package cm.billetterie.dto;

public record AgencePubliqueDto(
        Long id,
        String nom,
        String logo,
        String slogan,
        String ville,
        Double latitude,
        Double longitude) {
}
