package cm.billetterie.repository;

import cm.billetterie.entity.Billet;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BilletRepository extends JpaRepository<Billet, Long> {
    Optional<Billet> findByCodeUnique(String codeUnique);
    Optional<Billet> findByReservationId(Long reservationId);
    List<Billet> findByReservationIdIn(Collection<Long> reservationIds);
    boolean existsByCodeUnique(String codeUnique);
}
