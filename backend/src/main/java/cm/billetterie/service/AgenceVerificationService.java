package cm.billetterie.service;

import cm.billetterie.dto.BilletDto;
import cm.billetterie.entity.Billet;
import cm.billetterie.entity.Client;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutBillet;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.BilletRepository;
import cm.billetterie.repository.ClientRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.VoyageRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module AgenceVerification (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 2
 */
@Service
public class AgenceVerificationService {

    private final BilletRepository billetRepository;
    private final ReservationRepository reservationRepository;
    private final ClientRepository clientRepository;
    private final VoyageRepository voyageRepository;
    private final BilletService billetService;

    public AgenceVerificationService(BilletRepository billetRepository,
                                     ReservationRepository reservationRepository,
                                     ClientRepository clientRepository,
                                     VoyageRepository voyageRepository,
                                     BilletService billetService) {
        this.billetRepository = billetRepository;
        this.reservationRepository = reservationRepository;
        this.clientRepository = clientRepository;
        this.voyageRepository = voyageRepository;
        this.billetService = billetService;
    }

    /** RG13 : la première vérification passe le billet à UTILISE ; la deuxième est refusée. */
    @Transactional
    public BilletDto verifier(Long agenceId, String code) {
        if (code == null || code.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Le code du billet est obligatoire.");
        }
        Billet billet = billetRepository.findByCodeUnique(code.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Billet introuvable."));
        Reservation reservation = reservationRepository.findById(billet.getReservationId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Billet introuvable."));
        Voyage voyage = voyageRepository.findById(reservation.getVoyageId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Billet introuvable."));

        if (!agenceId.equals(voyage.getAgenceId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Billet introuvable.");
        }

        if (billet.getStatut() != StatutBillet.VALIDE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BILLET_INVALIDE",
                    "Ce billet n'est pas valide (statut " + billet.getStatut() + ").");
        }
        if (billet.getValideJusquA() != null && LocalDateTime.now().isAfter(billet.getValideJusquA())) {
            billet.setStatut(StatutBillet.EXPIRE);
            billetRepository.save(billet);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BILLET_INVALIDE", "Ce billet a expiré.");
        }

        billet.setStatut(StatutBillet.UTILISE);
        billetRepository.save(billet);
        return billetService.construireDto(billet);
    }

    /** Recherche par nom, prénom ou téléphone du client (RG13), limitée à l'agence du jeton. */
    public List<BilletDto> rechercher(Long agenceId, String q) {
        if (q == null || q.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Le texte de recherche est obligatoire.");
        }
        String recherche = VoyagePublicService.normaliser(q);

        List<Long> voyageIds = voyageRepository.findByAgenceIdOrderByDateHeureDepartDesc(agenceId).stream()
                .map(Voyage::getId)
                .toList();
        if (voyageIds.isEmpty()) {
            return List.of();
        }

        List<Reservation> reservations = reservationRepository.findByVoyageIdInOrderByCreeLeDesc(voyageIds);
        Map<Long, Client> clients = clientRepository.findAllById(
                        reservations.stream().map(Reservation::getClientId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Client::getId, Function.identity(), (a, b) -> a));
        Map<Long, Billet> billets = billetRepository.findByReservationIdIn(
                        reservations.stream().map(Reservation::getId).toList())
                .stream()
                .collect(Collectors.toMap(Billet::getReservationId, Function.identity(), (a, b) -> a));

        return reservations.stream()
                .filter(reservation -> {
                    Client client = clients.get(reservation.getClientId());
                    Billet billet = billets.get(reservation.getId());
                    if (client == null && billet == null) {
                        return false;
                    }
                    String contenu = String.join(" ",
                            client == null ? "" : valeur(client.getNom()),
                            client == null ? "" : valeur(client.getPrenom()),
                            client == null ? "" : valeur(client.getTelephone()),
                            billet == null ? "" : valeur(billet.getCodeUnique()));
                    return VoyagePublicService.normaliser(contenu).contains(recherche);
                })
                .map(reservation -> billets.get(reservation.getId()))
                .filter(java.util.Objects::nonNull)
                .map(billetService::construireDto)
                .toList();
    }

    private String valeur(String valeur) {
        return valeur == null ? "" : valeur;
    }
}
