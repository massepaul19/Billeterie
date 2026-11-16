package cm.billetterie.controller;

import cm.billetterie.dto.AgenceReservationDto;
import cm.billetterie.dto.PageResultat;
import cm.billetterie.service.AgenceReservationService;
import cm.billetterie.service.ContexteAgenceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur AgenceReservation - propriétaire : Back B (Patricia) - Sprint 2 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/agence/reservations")
public class AgenceReservationController {

    private final AgenceReservationService service;
    private final ContexteAgenceService contexte;

    public AgenceReservationController(AgenceReservationService service, ContexteAgenceService contexte) {
        this.service = service;
        this.contexte = contexte;
    }

    @GetMapping
    public PageResultat<AgenceReservationDto> lister(
            @RequestParam(required = false) String statut,
            @RequestParam(required = false) Long voyageId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille,
            HttpServletRequest requete) {
        return service.lister(contexte.agenceId(requete), statut, voyageId, page, taille);
    }
}
