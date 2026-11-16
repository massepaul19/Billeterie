package cm.billetterie.repository;

import cm.billetterie.entity.Paiement;
import cm.billetterie.entity.enums.StatutPaiement;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    Optional<Paiement> findFirstByReservationIdAndStatutOrderByIdDesc(Long reservationId, StatutPaiement statut);
}
