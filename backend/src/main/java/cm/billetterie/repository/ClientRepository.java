package cm.billetterie.repository;

import cm.billetterie.entity.Client;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<Client, Long> {
    Optional<Client> findFirstByTelephoneOrderByIdDesc(String telephone);
}
