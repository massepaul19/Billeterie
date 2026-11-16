package cm.billetterie.dto;

import java.time.LocalDateTime;

public record VoyageResumeDto(
        Long id,
        Agence agence,
        Lieu depart,
        Lieu arrivee,
        LocalDateTime dateHeureDepart,
        Integer dureeEstimeeMin,
        Integer prix,
        Vehicule vehicule) {

    public record Agence(Long id, String nom, String logo, String slogan) {
    }

    public record Lieu(String ville, String gare, String quartier) {
    }

    public record Vehicule(String type, Boolean clim, Boolean wifi, String image) {
    }
}
