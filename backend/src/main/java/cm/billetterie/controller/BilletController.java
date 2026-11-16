package cm.billetterie.controller;

import cm.billetterie.dto.AnnulationDto;
import cm.billetterie.dto.BilletDto;
import cm.billetterie.service.BilletService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur Billet - propriétaire : Back B (Patricia) - Sprint 2 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/billets")
public class BilletController {

    private final BilletService service;

    public BilletController(BilletService service) {
        this.service = service;
    }

    @GetMapping("/{code}")
    public BilletDto consulter(@PathVariable String code) {
        return service.consulter(code);
    }

    @GetMapping("/{code}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String code) {
        byte[] contenu = service.pdf(code);
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_PDF);
        entetes.setContentDisposition(ContentDisposition.attachment()
                .filename("billet-" + code + ".pdf")
                .build());
        return ResponseEntity.ok().headers(entetes).body(contenu);
    }

    @PostMapping("/{code}/annulation")
    public AnnulationDto annuler(@PathVariable String code) {
        return service.annuler(code);
    }
}
