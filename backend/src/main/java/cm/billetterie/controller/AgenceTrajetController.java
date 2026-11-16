package cm.billetterie.controller;

import cm.billetterie.dto.TrajetDto;
import cm.billetterie.dto.TrajetRequete;
import cm.billetterie.service.AgenceTrajetService;
import cm.billetterie.service.ContexteAgenceService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur AgenceTrajet - propriétaire : Back B (Patricia) - Sprint 1 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/agence/trajets")
public class AgenceTrajetController {

    private final AgenceTrajetService service;
    private final ContexteAgenceService contexte;

    public AgenceTrajetController(AgenceTrajetService service, ContexteAgenceService contexte) {
        this.service = service;
        this.contexte = contexte;
    }

    @GetMapping
    public List<TrajetDto> lister(HttpServletRequest requete) {
        return service.lister(contexte.agenceId(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TrajetDto creer(@RequestBody TrajetRequete corps, HttpServletRequest requete) {
        return service.creer(contexte.agenceId(requete), corps);
    }

    @PutMapping("/{id}")
    public TrajetDto modifier(@PathVariable Long id, @RequestBody TrajetRequete corps,
                              HttpServletRequest requete) {
        return service.modifier(contexte.agenceId(requete), id, corps);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id, HttpServletRequest requete) {
        service.supprimer(contexte.agenceId(requete), id);
    }
}
