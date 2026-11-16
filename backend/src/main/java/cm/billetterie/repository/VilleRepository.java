package cm.billetterie.repository;

import cm.billetterie.entity.Ville;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VilleRepository extends JpaRepository<Ville, Long> {
    List<Ville> findByNomContainingIgnoreCaseOrderByNomAsc(String nom);
    List<Ville> findAllByOrderByNomAsc();
}
