package cm.billetterie.controller;

import cm.billetterie.dto.ReservationDto;
import cm.billetterie.dto.ReservationRequete;
import cm.billetterie.service.ReservationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur Reservation - propriétaire : Back B (Patricia) - Sprint 2 - contrat : docs/API.md
 */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ReservationDto> creer(@RequestBody ReservationRequete corps,
                                                HttpServletRequest requete) {
        ReservationDto reservation = service.creer(corps, ipClient(requete));
        return ResponseEntity.status(HttpStatus.CREATED).body(reservation);
    }

    @GetMapping("/{id}")
    public ReservationDto consulter(@PathVariable Long id) {
        return service.consulter(id);
    }

    private String ipClient(HttpServletRequest requete) {
        String transmise = requete.getHeader("X-Forwarded-For");
        if (transmise != null && !transmise.isBlank()) {
            return transmise.split(",")[0].trim();
        }
        return requete.getRemoteAddr();
    }
}
