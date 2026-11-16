package cm.billetterie.repository;

import cm.billetterie.entity.Voyage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface VoyageRepository extends JpaRepository<Voyage, Long> {

    /** RG3 : décompte atomique. Retourne 1 si une place a été prise, 0 sinon (plus de place). */
    @Modifying
    @Transactional
    @Query("UPDATE Voyage v SET v.placesRestantes = v.placesRestantes - 1 WHERE v.id = :id AND v.placesRestantes >= 1")
    int reserverUnePlace(@Param("id") Long id);

    /** Libère une place (expiration, annulation). */
    @Modifying
    @Transactional
    @Query("UPDATE Voyage v SET v.placesRestantes = v.placesRestantes + 1 WHERE v.id = :id")
    int libererUnePlace(@Param("id") Long id);

    /** Passe un voyage à COMPLET dès que la dernière place vient d'être prise. */
    @Modifying
    @Transactional
    @Query(value = "UPDATE voyage SET statut = 'COMPLET' WHERE id = :id AND places_restantes = 0",
            nativeQuery = true)
    int marquerCompletSiPlein(@Param("id") Long id);

    /** Une place libérée rend de nouveau le voyage réservable s'il était complet. */
    @Modifying
    @Transactional
    @Query(value = "UPDATE voyage SET statut = 'PROGRAMME' WHERE id = :id AND statut = 'COMPLET' "
            + "AND places_restantes > 0", nativeQuery = true)
    int rouvrirSiPlaces(@Param("id") Long id);

    List<Voyage> findByAgenceIdOrderByDateHeureDepartDesc(Long agenceId);

    Optional<Voyage> findByIdAndAgenceId(Long id, Long agenceId);

    /**
     * Recherche publique : une ligne par voyage encore réservable (voyage programmé, place disponible,
     * agence active). Les filtres de date, de texte et de tri sont appliqués par le service pour rester
     * indépendants du format texte utilisé par SQLite.
     */
    @Query(value = """
            SELECT v.id, v.date_heure_depart, v.prix,
                   a.id, a.nom, a.logo, a.slogan,
                   vd.nom, gd.nom, gd.quartier, gd.latitude, gd.longitude,
                   va.nom, ga.nom, ga.quartier,
                   t.duree_estimee_min,
                   ve.type, ve.clim, ve.wifi, ve.image
            FROM voyage v
            JOIN agence a ON a.id = v.agence_id
            JOIN trajet t ON t.id = v.trajet_id
            JOIN gare gd ON gd.id = t.gare_depart_id
            JOIN gare ga ON ga.id = t.gare_arrivee_id
            JOIN ville vd ON vd.id = gd.ville_id
            JOIN ville va ON va.id = ga.ville_id
            JOIN vehicule ve ON ve.id = v.vehicule_id
            WHERE v.statut = 'PROGRAMME'
              AND v.places_restantes > 0
              AND a.actif = 1
            """, nativeQuery = true)
    List<Object[]> rechercherCandidats();
}
