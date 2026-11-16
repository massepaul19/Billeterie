package cm.billetterie.controller;

import cm.billetterie.dto.PrixRequete;
import cm.billetterie.dto.VoyageAgenceDto;
import cm.billetterie.dto.VoyageAgenceRequete;
import cm.billetterie.service.AgenceVoyageService;
import cm.billetterie.service.ContexteAgenceService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur AgenceVoyage - propriétaire : Back B (Patricia) - Sprint 1 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/agence/voyages")
public class AgenceVoyageController {

    private final AgenceVoyageService service;
    private final ContexteAgenceService contexte;

    public AgenceVoyageController(AgenceVoyageService service, ContexteAgenceService contexte) {
        this.service = service;
        this.contexte = contexte;
    }

    @GetMapping
    public List<VoyageAgenceDto> lister(HttpServletRequest requete) {
        return service.lister(contexte.agenceId(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VoyageAgenceDto creer(@RequestBody VoyageAgenceRequete corps, HttpServletRequest requete) {
        return service.creer(contexte.agenceId(requete), corps);
    }

    @PutMapping("/{id}")
    public VoyageAgenceDto modifier(@PathVariable Long id, @RequestBody VoyageAgenceRequete corps,
                                    HttpServletRequest requete) {
        return service.modifier(contexte.agenceId(requete), id, corps);
    }

    @PatchMapping("/{id}/prix")
    public VoyageAgenceDto modifierPrix(@PathVariable Long id, @RequestBody PrixRequete corps,
                                        HttpServletRequest requete) {
        return service.modifierPrix(contexte.agenceId(requete), id, corps == null ? null : corps.prix());
    }

    @PostMapping("/{id}/annulation")
    public VoyageAgenceDto annuler(@PathVariable Long id, HttpServletRequest requete) {
        return service.annuler(contexte.agenceId(requete), id);
    }
}
