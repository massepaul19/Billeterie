package cm.billetterie.repository;

import cm.billetterie.entity.Rappel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RappelRepository extends JpaRepository<Rappel, Long> {
}
