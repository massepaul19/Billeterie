package cm.billetterie.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Construit l'URL publique d'une image stockée sur le serveur (RG20).
 * Le stockage physique des fichiers appartient à Back A ; ce composant ne fait que transformer
 * le chemin relatif renvoyé par la base en URL affichable par le front.
 */
@Service
public class UrlFichierService {

    private final String urlPublique;

    public UrlFichierService(@Value("${billetterie.public-url:http://localhost:6012}") String urlPublique) {
        this.urlPublique = urlPublique.endsWith("/")
                ? urlPublique.substring(0, urlPublique.length() - 1)
                : urlPublique;
    }

    public String complet(String cheminRelatif) {
        if (cheminRelatif == null || cheminRelatif.isBlank()) {
            return null;
        }
        String chemin = cheminRelatif.trim().replace('\\', '/');
        if (chemin.startsWith("http://") || chemin.startsWith("https://")) {
            return chemin;
        }
        while (chemin.startsWith("/")) {
            chemin = chemin.substring(1);
        }
        return urlPublique + "/files/" + chemin;
    }
}
