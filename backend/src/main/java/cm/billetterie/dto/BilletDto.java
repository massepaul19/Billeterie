package cm.billetterie.dto;

import java.time.LocalDateTime;

public record BilletDto(
        String code,
        String statut,
        LocalDateTime valideJusquA,
        Client client,
        VoyageResumeDto voyage) {

    public record Client(String nom, String prenom) {
    }
}
