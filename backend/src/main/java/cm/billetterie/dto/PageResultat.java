package cm.billetterie.dto;

import java.util.List;

public record PageResultat<T>(
        List<T> contenu,
        int page,
        int taille,
        long total,
        boolean derniere) {

    public static <T> PageResultat<T> de(List<T> tous, int page, int taille, int pageDemandee, int tailleDemandee) {
        int total = tous.size();
        int debut = Math.min(page * taille, total);
        int fin = Math.min(debut + taille, total);
        return new PageResultat<>(
                tous.subList(debut, fin),
                pageDemandee,
                tailleDemandee,
                total,
                fin >= total);
    }
}
