package cm.billetterie.service;

import cm.billetterie.dto.TrajetDto;
import cm.billetterie.dto.TrajetRequete;
import cm.billetterie.entity.Gare;
import cm.billetterie.entity.Trajet;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.GareRepository;
import cm.billetterie.repository.TrajetRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module AgenceTrajet (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 1
 */
@Service
public class AgenceTrajetService {

    private final TrajetRepository trajetRepository;
    private final GareRepository gareRepository;

    public AgenceTrajetService(TrajetRepository trajetRepository, GareRepository gareRepository) {
        this.trajetRepository = trajetRepository;
        this.gareRepository = gareRepository;
    }

    public List<TrajetDto> lister(Long agenceId) {
        return trajetRepository.findByAgenceIdOrderByIdAsc(agenceId).stream()
                .map(this::versDto)
                .toList();
    }

    @Transactional
    public TrajetDto creer(Long agenceId, TrajetRequete requete) {
        if (requete == null) {
            throw validation("Le corps de la requête est obligatoire.");
        }
        Gare depart = gareDeLAgence(requete.gareDepartId(), agenceId);
        Gare arrivee = gareDeLAgence(requete.gareArriveeId(), agenceId);
        if (depart.getId().equals(arrivee.getId())) {
            throw validation("La gare de départ et la gare d'arrivée doivent être différentes.");
        }
        if (requete.dureeEstimeeMin() != null && requete.dureeEstimeeMin() <= 0) {
            throw validation("La durée estimée doit être supérieure à zéro.");
        }

        Trajet trajet = new Trajet();
        trajet.setAgenceId(agenceId);
        trajet.setGareDepartId(depart.getId());
        trajet.setGareArriveeId(arrivee.getId());
        trajet.setDureeEstimeeMin(requete.dureeEstimeeMin());
        return versDto(trajetRepository.save(trajet));
    }

    @Transactional
    public TrajetDto modifier(Long agenceId, Long id, TrajetRequete requete) {
        if (requete == null) {
            throw validation("Le corps de la requête est obligatoire.");
        }
        Trajet trajet = trajetDeLAgence(agenceId, id);
        Gare depart = gareDeLAgence(requete.gareDepartId(), agenceId);
        Gare arrivee = gareDeLAgence(requete.gareArriveeId(), agenceId);
        if (depart.getId().equals(arrivee.getId())) {
            throw validation("La gare de départ et la gare d'arrivée doivent être différentes.");
        }
        if (requete.dureeEstimeeMin() != null && requete.dureeEstimeeMin() <= 0) {
            throw validation("La durée estimée doit être supérieure à zéro.");
        }

        trajet.setGareDepartId(depart.getId());
        trajet.setGareArriveeId(arrivee.getId());
        trajet.setDureeEstimeeMin(requete.dureeEstimeeMin());
        return versDto(trajetRepository.save(trajet));
    }

    @Transactional
    public void supprimer(Long agenceId, Long id) {
        Trajet trajet = trajetDeLAgence(agenceId, id);
        try {
            trajetRepository.delete(trajet);
            trajetRepository.flush();
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.CONFLICT, "TRAJET_UTILISE",
                    "Ce trajet est utilisé par un voyage et ne peut pas être supprimé.");
        }
    }

    private Trajet trajetDeLAgence(Long agenceId, Long id) {
        if (id == null) {
            throw validation("L'identifiant du trajet est obligatoire.");
        }
        return trajetRepository.findByIdAndAgenceId(id, agenceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Trajet introuvable."));
    }

    /** RG17 : les deux gares doivent appartenir à l'agence du jeton. */
    private Gare gareDeLAgence(Long gareId, Long agenceId) {
        if (gareId == null) {
            throw validation("Les gares de départ et d'arrivée sont obligatoires.");
        }
        return gareRepository.findByIdAndAgenceId(gareId, agenceId)
                .orElseThrow(() -> validation("Chaque gare du trajet doit appartenir à votre agence."));
    }

    private TrajetDto versDto(Trajet trajet) {
        return new TrajetDto(trajet.getId(), trajet.getGareDepartId(), trajet.getGareArriveeId(),
                trajet.getDureeEstimeeMin());
    }

    private ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", message);
    }
}
