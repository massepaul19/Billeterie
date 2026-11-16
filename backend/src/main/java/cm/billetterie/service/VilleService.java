package cm.billetterie.service;

import cm.billetterie.dto.VilleDto;
import cm.billetterie.repository.VilleRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Logique métier du module Ville (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 1
 */
@Service
public class VilleService {

    private final VilleRepository villeRepository;

    public VilleService(VilleRepository villeRepository) {
        this.villeRepository = villeRepository;
    }

    public List<VilleDto> rechercher(String q) {
        List<cm.billetterie.entity.Ville> villes;
        if (q == null || q.isBlank()) {
            villes = villeRepository.findAllByOrderByNomAsc();
        } else {
            villes = villeRepository.findByNomContainingIgnoreCaseOrderByNomAsc(q.trim());
        }
        return villes.stream().map(v -> new VilleDto(v.getId(), v.getNom())).toList();
    }
}
