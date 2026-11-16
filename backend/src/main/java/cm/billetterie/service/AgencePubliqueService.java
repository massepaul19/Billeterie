package cm.billetterie.service;

import cm.billetterie.dto.AgencePubliqueDto;
import cm.billetterie.entity.Agence;
import cm.billetterie.entity.Ville;
import cm.billetterie.repository.AgenceRepository;
import cm.billetterie.repository.VilleRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Logique métier du module AgencePublique (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 1
 */
@Service
public class AgencePubliqueService {

    private final AgenceRepository agenceRepository;
    private final VilleRepository villeRepository;
    private final UrlFichierService urlFichierService;

    public AgencePubliqueService(AgenceRepository agenceRepository,
                                 VilleRepository villeRepository,
                                 UrlFichierService urlFichierService) {
        this.agenceRepository = agenceRepository;
        this.villeRepository = villeRepository;
        this.urlFichierService = urlFichierService;
    }

    /** RG16 : seules les agences actives sont exposées au public. */
    public List<AgencePubliqueDto> listerActives() {
        Map<Long, String> villes = villeRepository.findAll().stream()
                .collect(Collectors.toMap(Ville::getId, Ville::getNom, (a, b) -> a));
        return agenceRepository.findByActifTrueOrderByNomAsc().stream()
                .map(agence -> versDto(agence, villes::get))
                .toList();
    }

    private AgencePubliqueDto versDto(Agence agence, Function<Long, String> villes) {
        return new AgencePubliqueDto(
                agence.getId(),
                agence.getNom(),
                urlFichierService.complet(agence.getLogo()),
                agence.getSlogan(),
                villes.apply(agence.getVilleId()),
                agence.getLatitude(),
                agence.getLongitude());
    }
}
