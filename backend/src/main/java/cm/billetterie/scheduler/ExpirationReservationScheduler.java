package cm.billetterie.scheduler;

import cm.billetterie.service.ReservationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExpirationReservationScheduler {

    private final ReservationService reservationService;

    public ExpirationReservationScheduler(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    /** RG4 : toutes les minutes, passer à EXPIREE les réservations EN_ATTENTE dont expire_a est dépassé
     *  et libérer la place. */
    @Scheduled(fixedDelay = 60_000)
    public void expirerLesReservations() {
        reservationService.expirerLesReservationsExpirees();
    }
}
