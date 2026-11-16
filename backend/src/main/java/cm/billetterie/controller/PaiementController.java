package cm.billetterie.controller;

import cm.billetterie.dto.PaiementDto;
import cm.billetterie.dto.PaiementRequete;
import cm.billetterie.service.PaiementService;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur Paiement - propriétaire : Back B (Patricia) - Sprint 2 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/paiements")
public class PaiementController {

    private final PaiementService service;

    public PaiementController(PaiementService service) {
        this.service = service;
    }

    @PostMapping
    public PaiementDto payer(@RequestBody PaiementRequete corps) {
        return service.payer(corps);
    }
}
