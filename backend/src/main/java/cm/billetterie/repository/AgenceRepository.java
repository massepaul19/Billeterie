package cm.billetterie.repository;

import cm.billetterie.entity.Agence;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgenceRepository extends JpaRepository<Agence, Long> {
    List<Agence> findByActifTrueOrderByNomAsc();
    Optional<Agence> findByIdAndActifTrue(Long id);
}
