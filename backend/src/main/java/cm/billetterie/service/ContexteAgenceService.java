package cm.billetterie.service;

import cm.billetterie.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Extrait l'agenceId du jeton (RG14). Le filtre JWT est du ressort de Back A ; ce composant lit
 * l'attribut de requête que ce filtre posera, et sait aussi décoder la charge utile d'un JWT pour
 * que les routes d'agence restent testables avant l'intégration de la sécurité.
 */
@Service
public class ContexteAgenceService {

    private final ObjectMapper objectMapper;

    public ContexteAgenceService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Long agenceId(HttpServletRequest requete) {
        Object attribut = requete.getAttribute("agenceId");
        if (attribut != null) {
            return convertirEnLong(attribut);
        }

        String autorisation = requete.getHeader("Authorization");
        if (autorisation == null || !autorisation.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Authentification requise.");
        }

        String jeton = autorisation.substring("Bearer ".length()).trim();
        String[] parties = jeton.split("\\.");
        if (parties.length < 2) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Jeton invalide.");
        }

        try {
            byte[] charge = Base64.getUrlDecoder().decode(parties[1]);
            JsonNode noeud = objectMapper.readTree(new String(charge, StandardCharsets.UTF_8));

            String role = texte(noeud, "role");
            if (role != null && !"ADMIN_AGENCE".equals(role)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "INTERDIT", "Ce compte n'est pas un administrateur d'agence.");
            }

            Long agenceId = nombre(noeud, "agenceId");
            if (agenceId == null) {
                agenceId = nombre(noeud, "agence_id");
            }
            if (agenceId == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Le jeton ne contient pas d'agence.");
            }
            return agenceId;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Jeton invalide.");
        }
    }

    private Long convertirEnLong(Object valeur) {
        if (valeur instanceof Number nombre) {
            return nombre.longValue();
        }
        try {
            return Long.valueOf(valeur.toString());
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Agence du jeton invalide.");
        }
    }

    private String texte(JsonNode noeud, String champ) {
        JsonNode valeur = noeud.get(champ);
        return valeur == null || valeur.isNull() ? null : valeur.asText();
    }

    private Long nombre(JsonNode noeud, String champ) {
        JsonNode valeur = noeud.get(champ);
        if (valeur == null || valeur.isNull()) {
            return null;
        }
        if (valeur.isNumber()) {
            return valeur.longValue();
        }
        try {
            return Long.valueOf(valeur.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
