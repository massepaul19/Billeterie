package cm.billetterie.repository;

import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.enums.StatutReservation;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByStatutAndExpireABefore(StatutReservation statut, LocalDateTime date);

    List<Reservation> findByVoyageIdOrderByIdAsc(Long voyageId);

    List<Reservation> findByVoyageIdAndStatutIn(Long voyageId, Collection<StatutReservation> statuts);

    List<Reservation> findByVoyageIdInOrderByCreeLeDesc(Collection<Long> voyageIds);

    List<Reservation> findByVoyageIdInAndStatutOrderByCreeLeDesc(Collection<Long> voyageIds,
                                                                  StatutReservation statut);

    long countByVoyageIdAndStatut(Long voyageId, StatutReservation statut);

    long countByIpClientAndStatut(String ipClient, StatutReservation statut);

    @Query("""
            SELECT COUNT(r) FROM Reservation r, Client c
            WHERE r.clientId = c.id AND c.telephone = :telephone AND r.statut = :statut
            """)
    long compterEnAttenteParTelephone(@Param("telephone") String telephone,
                                      @Param("statut") StatutReservation statut);

    @Query("""
            SELECT COUNT(r) FROM Reservation r, Client c
            WHERE r.clientId = c.id AND c.telephone = :telephone AND r.statut = :statut
              AND r.expireA > :maintenant
            """)
    long compterEnAttenteValideParTelephone(@Param("telephone") String telephone,
                                            @Param("statut") StatutReservation statut,
                                            @Param("maintenant") LocalDateTime maintenant);

    long countByIpClientAndStatutAndExpireAAfter(String ipClient, StatutReservation statut,
                                                 LocalDateTime maintenant);
}
