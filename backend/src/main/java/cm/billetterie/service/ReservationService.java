package cm.billetterie.service;

import cm.billetterie.dto.ReservationDto;
import cm.billetterie.dto.ReservationRequete;
import cm.billetterie.entity.Agence;
import cm.billetterie.entity.Client;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutReservation;
import cm.billetterie.entity.enums.StatutVoyage;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.AgenceRepository;
import cm.billetterie.repository.ClientRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.VoyageRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module Reservation (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 2
 */
@Service
public class ReservationService {

    private final VoyageRepository voyageRepository;
    private final AgenceRepository agenceRepository;
    private final ReservationRepository reservationRepository;
    private final ClientRepository clientRepository;
    private final long dureeBlocageMinutes;
    private final long maxEnAttente;

    public ReservationService(VoyageRepository voyageRepository,
                              AgenceRepository agenceRepository,
                              ReservationRepository reservationRepository,
                              ClientRepository clientRepository,
                              @Value("${billetterie.reservation.duree-blocage-minutes:5}") long dureeBlocageMinutes,
                              @Value("${billetterie.reservation.max-en-attente-par-telephone:3}") long maxEnAttente) {
        this.voyageRepository = voyageRepository;
        this.agenceRepository = agenceRepository;
        this.reservationRepository = reservationRepository;
        this.clientRepository = clientRepository;
        this.dureeBlocageMinutes = dureeBlocageMinutes;
        this.maxEnAttente = maxEnAttente;
    }

    /**
     * RG1-RG4 et RG19 : une réservation = une place, blocage de 5 minutes, décompte atomique,
     * maximum de 3 réservations en attente par téléphone et par IP.
     */
    @Transactional
    public ReservationDto creer(ReservationRequete requete, String ipClient) {
        validerRequete(requete);

        Voyage voyage = voyageRepository.findById(requete.voyageId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Voyage introuvable."));
        verifierVoyageReservable(voyage);

        LocalDateTime maintenant = LocalDateTime.now();
        String telephone = requete.telephone().trim();

        long enAttenteTelephone = reservationRepository.compterEnAttenteValideParTelephone(
                telephone, StatutReservation.EN_ATTENTE, maintenant);
        long enAttenteIp = ipClient == null || ipClient.isBlank()
                ? 0
                : reservationRepository.countByIpClientAndStatutAndExpireAAfter(
                        ipClient, StatutReservation.EN_ATTENTE, maintenant);
        if (enAttenteTelephone >= maxEnAttente || enAttenteIp >= maxEnAttente) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TROP_DE_RESERVATIONS",
                    "Vous avez déjà " + maxEnAttente + " réservations en attente. "
                            + "Finalisez ou attendez leur expiration.");
        }

        int placePrise = voyageRepository.reserverUnePlace(voyage.getId());
        if (placePrise == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PLACES_INDISPONIBLES",
                    "Il n'y a plus de place pour ce voyage.");
        }
        voyageRepository.marquerCompletSiPlein(voyage.getId());

        Client client = clientRepository.findFirstByTelephoneOrderByIdDesc(telephone).orElseGet(Client::new);
        client.setNom(requete.nom().trim());
        client.setPrenom(requete.prenom().trim());
        client.setTelephone(telephone);
        if (requete.email() != null && !requete.email().isBlank()) {
            client.setEmail(requete.email().trim());
        }
        client = clientRepository.save(client);

        Reservation reservation = new Reservation();
        reservation.setVoyageId(voyage.getId());
        reservation.setClientId(client.getId());
        reservation.setMontant(voyage.getPrix());
        reservation.setCommission(0);
        reservation.setStatut(StatutReservation.EN_ATTENTE);
        reservation.setCreeLe(maintenant);
        reservation.setExpireA(maintenant.plusMinutes(dureeBlocageMinutes));
        reservation.setIpClient(ipClient);

        return versDto(reservationRepository.save(reservation));
    }

    /** GET /api/reservations/{id} : renvoie toujours le statut à jour. */
    @Transactional
    public ReservationDto consulter(Long id) {
        if (id == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "L'identifiant est obligatoire.");
        }
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Réservation introuvable."));
        expirerSiNecessaire(reservation);
        return versDto(reservation);
    }

    /** RG4 : une réservation non payée après 5 minutes passe à EXPIREE et sa place est libérée. */
    @Transactional
    public int expirerLesReservationsExpirees() {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Reservation> aExpirer = reservationRepository.findByStatutAndExpireABefore(
                StatutReservation.EN_ATTENTE, maintenant);
        for (Reservation reservation : aExpirer) {
            expirer(reservation);
        }
        return aExpirer.size();
    }

    @Transactional
    public void expirer(Reservation reservation) {
        if (reservation.getStatut() != StatutReservation.EN_ATTENTE) {
            return;
        }
        reservation.setStatut(StatutReservation.EXPIREE);
        reservationRepository.save(reservation);
        voyageRepository.libererUnePlace(reservation.getVoyageId());
        voyageRepository.rouvrirSiPlaces(reservation.getVoyageId());
    }

    private void expirerSiNecessaire(Reservation reservation) {
        if (reservation.getStatut() == StatutReservation.EN_ATTENTE
                && reservation.getExpireA() != null
                && !reservation.getExpireA().isAfter(LocalDateTime.now())) {
            expirer(reservation);
        }
    }

    private void verifierVoyageReservable(Voyage voyage) {
        Agence agence = agenceRepository.findById(voyage.getAgenceId()).orElse(null);
        boolean agenceActive = agence != null && Boolean.TRUE.equals(agence.getActif());
        boolean futur = voyage.getDateHeureDepart() != null
                && voyage.getDateHeureDepart().isAfter(LocalDateTime.now());
        boolean disponible = voyage.getPlacesRestantes() != null && voyage.getPlacesRestantes() > 0;
        if (!agenceActive || !futur || voyage.getStatut() != StatutVoyage.PROGRAMME || !disponible) {
            throw new ApiException(HttpStatus.CONFLICT, "PLACES_INDISPONIBLES",
                    "Il n'y a plus de place pour ce voyage.");
        }
    }

    private void validerRequete(ReservationRequete requete) {
        if (requete == null) {
            throw validation("Le corps de la requête est obligatoire.");
        }
        if (requete.voyageId() == null) {
            throw validation("Le voyage est obligatoire.");
        }
        if (requete.nom() == null || requete.nom().isBlank()) {
            throw validation("Le nom est obligatoire.");
        }
        if (requete.prenom() == null || requete.prenom().isBlank()) {
            throw validation("Le prénom est obligatoire.");
        }
        if (requete.telephone() == null || requete.telephone().isBlank()) {
            throw validation("Le téléphone est obligatoire.");
        }
        if (requete.email() != null && !requete.email().isBlank() && !requete.email().contains("@")) {
            throw validation("L'adresse email est invalide.");
        }
    }

    private ReservationDto versDto(Reservation reservation) {
        return new ReservationDto(
                reservation.getId(),
                reservation.getVoyageId(),
                reservation.getStatut() == null ? null : reservation.getStatut().name(),
                reservation.getMontant(),
                reservation.getExpireA());
    }

    private ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", message);
    }
}
