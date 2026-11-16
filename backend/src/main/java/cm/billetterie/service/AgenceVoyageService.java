package cm.billetterie.service;

import cm.billetterie.dto.VoyageAgenceDto;
import cm.billetterie.dto.VoyageAgenceRequete;
import cm.billetterie.entity.Billet;
import cm.billetterie.entity.Remboursement;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Trajet;
import cm.billetterie.entity.Vehicule;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutBillet;
import cm.billetterie.entity.enums.StatutRemboursement;
import cm.billetterie.entity.enums.StatutReservation;
import cm.billetterie.entity.enums.StatutVoyage;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.BilletRepository;
import cm.billetterie.repository.RemboursementRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.TrajetRepository;
import cm.billetterie.repository.VehiculeRepository;
import cm.billetterie.repository.VoyageRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module AgenceVoyage (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 1
 */
@Service
public class AgenceVoyageService {

    private final VoyageRepository voyageRepository;
    private final TrajetRepository trajetRepository;
    private final VehiculeRepository vehiculeRepository;
    private final ReservationRepository reservationRepository;
    private final RemboursementRepository remboursementRepository;
    private final BilletRepository billetRepository;

    public AgenceVoyageService(VoyageRepository voyageRepository,
                               TrajetRepository trajetRepository,
                               VehiculeRepository vehiculeRepository,
                               ReservationRepository reservationRepository,
                               RemboursementRepository remboursementRepository,
                               BilletRepository billetRepository) {
        this.voyageRepository = voyageRepository;
        this.trajetRepository = trajetRepository;
        this.vehiculeRepository = vehiculeRepository;
        this.reservationRepository = reservationRepository;
        this.remboursementRepository = remboursementRepository;
        this.billetRepository = billetRepository;
    }

    public List<VoyageAgenceDto> lister(Long agenceId) {
        return voyageRepository.findByAgenceIdOrderByDateHeureDepartDesc(agenceId).stream()
                .map(this::versDto)
                .toList();
    }

    @Transactional
    public VoyageAgenceDto creer(Long agenceId, VoyageAgenceRequete requete) {
        if (requete == null) {
            throw validation("Le corps de la requête est obligatoire.");
        }
        Trajet trajet = trajetDeLAgence(agenceId, requete.trajetId());
        Vehicule vehicule = vehiculeDeLAgence(agenceId, requete.vehiculeId());
        validerDateEtPrix(requete.dateHeureDepart(), requete.prix());

        Voyage voyage = new Voyage();
        voyage.setAgenceId(agenceId);
        voyage.setTrajetId(trajet.getId());
        voyage.setVehiculeId(vehicule.getId());
        voyage.setDateHeureDepart(requete.dateHeureDepart());
        voyage.setPrix(requete.prix());
        voyage.setPlacesRestantes(vehicule.getNbPlaces());
        voyage.setStatut(StatutVoyage.PROGRAMME);
        return versDto(voyageRepository.save(voyage));
    }

    @Transactional
    public VoyageAgenceDto modifier(Long agenceId, Long id, VoyageAgenceRequete requete) {
        if (requete == null) {
            throw validation("Le corps de la requête est obligatoire.");
        }
        Voyage voyage = voyageDeLAgence(agenceId, id);
        if (voyage.getStatut() == StatutVoyage.ANNULE) {
            throw new ApiException(HttpStatus.CONFLICT, "VOYAGE_ANNULE",
                    "Un voyage annulé ne peut plus être modifié.");
        }
        Trajet trajet = trajetDeLAgence(agenceId, requete.trajetId());
        Vehicule nouveauVehicule = vehiculeDeLAgence(agenceId, requete.vehiculeId());
        validerDateEtPrix(requete.dateHeureDepart(), requete.prix());

        int placesUtilisees = 0;
        if (voyage.getPlacesRestantes() != null) {
            Vehicule ancienVehicule = vehiculeRepository.findById(voyage.getVehiculeId()).orElse(null);
            int ancienneCapacite = ancienVehicule == null || ancienVehicule.getNbPlaces() == null
                    ? voyage.getPlacesRestantes()
                    : ancienVehicule.getNbPlaces();
            placesUtilisees = Math.max(0, ancienneCapacite - voyage.getPlacesRestantes());
        }
        int nouvellesPlaces = nouveauVehicule.getNbPlaces() - placesUtilisees;
        if (nouvellesPlaces < 0) {
            throw validation("Le nouveau véhicule n'a pas assez de places pour les réservations existantes.");
        }

        voyage.setTrajetId(trajet.getId());
        voyage.setVehiculeId(nouveauVehicule.getId());
        voyage.setDateHeureDepart(requete.dateHeureDepart());
        voyage.setPrix(requete.prix());
        voyage.setPlacesRestantes(nouvellesPlaces);
        voyage.setStatut(nouvellesPlaces == 0 ? StatutVoyage.COMPLET : StatutVoyage.PROGRAMME);
        return versDto(voyageRepository.save(voyage));
    }

    /** RG6 : le prix d'un voyage ne modifie jamais le montant des réservations déjà payées. */
    @Transactional
    public VoyageAgenceDto modifierPrix(Long agenceId, Long id, Integer prix) {
        if (prix == null || prix < 0) {
            throw validation("Le prix doit être un entier positif ou nul.");
        }
        Voyage voyage = voyageDeLAgence(agenceId, id);
        if (voyage.getStatut() == StatutVoyage.ANNULE) {
            throw new ApiException(HttpStatus.CONFLICT, "VOYAGE_ANNULE",
                    "Un voyage annulé ne peut plus être modifié.");
        }
        voyage.setPrix(prix);
        return versDto(voyageRepository.save(voyage));
    }

    /** RG10 : annulation par l'agence -> remboursement à 100 % de chaque réservation payée. */
    @Transactional
    public VoyageAgenceDto annuler(Long agenceId, Long id) {
        Voyage voyage = voyageDeLAgence(agenceId, id);
        if (voyage.getStatut() == StatutVoyage.ANNULE) {
            throw new ApiException(HttpStatus.CONFLICT, "VOYAGE_DEJA_ANNULE",
                    "Ce voyage est déjà annulé.");
        }

        LocalDateTime maintenant = LocalDateTime.now();
        for (Reservation reservation : reservationRepository.findByVoyageIdOrderByIdAsc(voyage.getId())) {
            if (reservation.getStatut() == StatutReservation.PAYEE) {
                Remboursement remboursement = new Remboursement();
                remboursement.setReservationId(reservation.getId());
                remboursement.setMontant(reservation.getMontant());
                remboursement.setMotif("Annulation du voyage par l'agence");
                remboursement.setStatut(StatutRemboursement.DEMANDE);
                remboursement.setCreeLe(maintenant);
                remboursementRepository.save(remboursement);

                billetRepository.findByReservationId(reservation.getId()).ifPresent(billet -> {
                    billet.setStatut(StatutBillet.ANNULE);
                    billetRepository.save(billet);
                });
                reservation.setStatut(StatutReservation.ANNULEE);
                reservationRepository.save(reservation);
            } else if (reservation.getStatut() == StatutReservation.EN_ATTENTE) {
                reservation.setStatut(StatutReservation.ANNULEE);
                reservationRepository.save(reservation);
            }
        }

        voyage.setStatut(StatutVoyage.ANNULE);
        return versDto(voyageRepository.save(voyage));
    }

    private void validerDateEtPrix(LocalDateTime dateHeureDepart, Integer prix) {
        if (dateHeureDepart == null) {
            throw validation("La date et l'heure de départ sont obligatoires.");
        }
        if (!dateHeureDepart.isAfter(LocalDateTime.now())) {
            throw validation("La date de départ doit être dans le futur.");
        }
        if (prix == null || prix < 0) {
            throw validation("Le prix doit être un entier positif ou nul.");
        }
    }

    private Trajet trajetDeLAgence(Long agenceId, Long trajetId) {
        if (trajetId == null) {
            throw validation("Le trajet est obligatoire.");
        }
        return trajetRepository.findByIdAndAgenceId(trajetId, agenceId)
                .orElseThrow(() -> validation("Le trajet doit appartenir à votre agence."));
    }

    private Vehicule vehiculeDeLAgence(Long agenceId, Long vehiculeId) {
        if (vehiculeId == null) {
            throw validation("Le véhicule est obligatoire.");
        }
        return vehiculeRepository.findByIdAndAgenceId(vehiculeId, agenceId)
                .orElseThrow(() -> validation("Le véhicule doit appartenir à votre agence."));
    }

    private Voyage voyageDeLAgence(Long agenceId, Long id) {
        if (id == null) {
            throw validation("L'identifiant du voyage est obligatoire.");
        }
        return voyageRepository.findByIdAndAgenceId(id, agenceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Voyage introuvable."));
    }

    private VoyageAgenceDto versDto(Voyage voyage) {
        return new VoyageAgenceDto(
                voyage.getId(),
                voyage.getTrajetId(),
                voyage.getVehiculeId(),
                voyage.getDateHeureDepart(),
                voyage.getPrix(),
                voyage.getPlacesRestantes(),
                voyage.getStatut() == null ? null : voyage.getStatut().name());
    }

    private ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", message);
    }
}
