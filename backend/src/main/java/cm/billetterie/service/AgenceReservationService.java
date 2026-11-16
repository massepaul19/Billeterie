package cm.billetterie.service;

import cm.billetterie.dto.AgenceReservationDto;
import cm.billetterie.dto.PageResultat;
import cm.billetterie.entity.Billet;
import cm.billetterie.entity.Client;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutReservation;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.BilletRepository;
import cm.billetterie.repository.ClientRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.VoyageRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Logique métier du module AgenceReservation (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 2
 */
@Service
public class AgenceReservationService {

    private static final int TAILLE_MAX = 100;

    private final VoyageRepository voyageRepository;
    private final ReservationRepository reservationRepository;
    private final ClientRepository clientRepository;
    private final BilletRepository billetRepository;

    public AgenceReservationService(VoyageRepository voyageRepository,
                                    ReservationRepository reservationRepository,
                                    ClientRepository clientRepository,
                                    BilletRepository billetRepository) {
        this.voyageRepository = voyageRepository;
        this.reservationRepository = reservationRepository;
        this.clientRepository = clientRepository;
        this.billetRepository = billetRepository;
    }

    /** RG14 : seules les réservations des voyages de l'agence du jeton sont visibles. */
    public PageResultat<AgenceReservationDto> lister(Long agenceId, String statut, Long voyageId,
                                                     int page, int taille) {
        validerPagination(page, taille);
        StatutReservation statutFiltre = analyserStatut(statut);

        List<Long> voyageIds;
        if (voyageId != null) {
            Voyage voyage = voyageRepository.findByIdAndAgenceId(voyageId, agenceId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE",
                            "Voyage introuvable."));
            voyageIds = List.of(voyage.getId());
        } else {
            voyageIds = voyageRepository.findByAgenceIdOrderByDateHeureDepartDesc(agenceId).stream()
                    .map(Voyage::getId)
                    .toList();
        }

        List<Reservation> reservations;
        if (voyageIds.isEmpty()) {
            reservations = List.of();
        } else if (statutFiltre == null) {
            reservations = reservationRepository.findByVoyageIdInOrderByCreeLeDesc(voyageIds);
        } else {
            reservations = reservationRepository.findByVoyageIdInAndStatutOrderByCreeLeDesc(voyageIds, statutFiltre);
        }

        List<Long> clientIds = reservations.stream().map(Reservation::getClientId).distinct().toList();
        Map<Long, Client> clients = clientRepository.findAllById(clientIds).stream()
                .collect(Collectors.toMap(Client::getId, Function.identity(), (a, b) -> a));
        List<Long> reservationIds = reservations.stream().map(Reservation::getId).toList();
        Map<Long, Billet> billets = reservationIds.isEmpty()
                ? Map.of()
                : billetRepository.findByReservationIdIn(reservationIds).stream()
                        .collect(Collectors.toMap(Billet::getReservationId, Function.identity(), (a, b) -> a));

        List<AgenceReservationDto> dtos = reservations.stream()
                .map(reservation -> versDto(reservation, clients.get(reservation.getClientId()),
                        billets.get(reservation.getId())))
                .toList();
        return PageResultat.de(dtos, page, taille, page, taille);
    }

    private AgenceReservationDto versDto(Reservation reservation, Client client, Billet billet) {
        AgenceReservationDto.Client clientDto = client == null ? null : new AgenceReservationDto.Client(
                client.getId(), client.getNom(), client.getPrenom(), client.getTelephone(), client.getEmail());
        AgenceReservationDto.Billet billetDto = billet == null ? null : new AgenceReservationDto.Billet(
                billet.getCodeUnique(), billet.getStatut() == null ? null : billet.getStatut().name());
        return new AgenceReservationDto(
                reservation.getId(),
                reservation.getVoyageId(),
                reservation.getMontant(),
                reservation.getCommission(),
                reservation.getStatut() == null ? null : reservation.getStatut().name(),
                reservation.getExpireA(),
                reservation.getCreeLe(),
                clientDto,
                billetDto);
    }

    private StatutReservation analyserStatut(String statut) {
        if (statut == null || statut.isBlank()) {
            return null;
        }
        try {
            return StatutReservation.valueOf(statut.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Statut de réservation invalide.");
        }
    }

    private void validerPagination(int page, int taille) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Le numéro de page doit être positif.");
        }
        if (taille <= 0 || taille > TAILLE_MAX) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION",
                    "La taille de page doit être comprise entre 1 et " + TAILLE_MAX + ".");
        }
    }
}
