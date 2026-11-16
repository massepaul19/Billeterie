package cm.billetterie.controller;

import cm.billetterie.dto.BilletDto;
import cm.billetterie.dto.VerificationRequete;
import cm.billetterie.service.AgenceVerificationService;
import cm.billetterie.service.ContexteAgenceService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur AgenceVerification - propriétaire : Back B (Patricia) - Sprint 2 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/agence/billets")
public class AgenceVerificationController {

    private final AgenceVerificationService service;
    private final ContexteAgenceService contexte;

    public AgenceVerificationController(AgenceVerificationService service, ContexteAgenceService contexte) {
        this.service = service;
        this.contexte = contexte;
    }

    @PostMapping("/verification")
    public BilletDto verifier(@RequestBody VerificationRequete corps, HttpServletRequest requete) {
        return service.verifier(contexte.agenceId(requete), corps == null ? null : corps.code());
    }

    @GetMapping("/recherche")
    public List<BilletDto> rechercher(@RequestParam(required = false) String q, HttpServletRequest requete) {
        return service.rechercher(contexte.agenceId(requete), q);
    }
}
