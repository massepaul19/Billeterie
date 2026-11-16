package cm.billetterie.controller;

import cm.billetterie.dto.PageResultat;
import cm.billetterie.dto.VoyageResumeDto;
import cm.billetterie.service.VoyagePublicService;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur VoyagePublic - propriétaire : Back B (Patricia) - Sprint 1 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/voyages")
public class VoyagePublicController {

    private final VoyagePublicService service;

    public VoyagePublicController(VoyagePublicService service) {
        this.service = service;
    }

    @GetMapping
    public PageResultat<VoyageResumeDto> rechercher(
            @RequestParam(required = false) String depart,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) String dateDebut,
            @RequestParam(required = false) String dateFin,
            @RequestParam(required = false) String heure,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String clim,
            @RequestParam(required = false) String wifi,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return service.rechercher(depart, destination, dateDebut, dateFin, heure, type, clim, wifi, q,
                latitude, longitude, page, taille);
    }

    @GetMapping("/{id}")
    public VoyageResumeDto detail(@PathVariable Long id) {
        return service.detail(id);
    }
}
