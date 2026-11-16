package cm.billetterie.controller;

import cm.billetterie.dto.AgencePubliqueDto;
import cm.billetterie.service.AgencePubliqueService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur AgencePublique - propriétaire : Back B (Patricia) - Sprint 1 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/agences")
public class AgencePubliqueController {

    private final AgencePubliqueService service;

    public AgencePubliqueController(AgencePubliqueService service) {
        this.service = service;
    }

    @GetMapping
    public List<AgencePubliqueDto> lister() {
        return service.listerActives();
    }
}
