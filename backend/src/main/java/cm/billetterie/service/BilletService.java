package cm.billetterie.service;

import cm.billetterie.dto.AnnulationDto;
import cm.billetterie.dto.BilletDto;
import cm.billetterie.dto.RemboursementDto;
import cm.billetterie.entity.Billet;
import cm.billetterie.entity.Client;
import cm.billetterie.entity.Remboursement;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutBillet;
import cm.billetterie.entity.enums.StatutRemboursement;
import cm.billetterie.entity.enums.StatutReservation;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.BilletRepository;
import cm.billetterie.repository.ClientRepository;
import cm.billetterie.repository.RemboursementRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.VoyageRepository;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module Billet (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 2
 */
@Service
public class BilletService {

    private final BilletRepository billetRepository;
    private final ReservationRepository reservationRepository;
    private final ClientRepository clientRepository;
    private final VoyageRepository voyageRepository;
    private final RemboursementRepository remboursementRepository;
    private final VoyagePublicService voyagePublicService;
    private final BilletPdfService billetPdfService;
    private final long delaiAnnulationHeures;
    private final int retenuePourcentage;

    public BilletService(BilletRepository billetRepository,
                         ReservationRepository reservationRepository,
                         ClientRepository clientRepository,
                         VoyageRepository voyageRepository,
                         RemboursementRepository remboursementRepository,
                         VoyagePublicService voyagePublicService,
                         BilletPdfService billetPdfService,
                         @Value("${billetterie.annulation.delai-limite-heures:2}") long delaiAnnulationHeures,
                         @Value("${billetterie.annulation.retenue-pourcentage:5}") int retenuePourcentage) {
        this.billetRepository = billetRepository;
        this.reservationRepository = reservationRepository;
        this.clientRepository = clientRepository;
        this.voyageRepository = voyageRepository;
        this.remboursementRepository = remboursementRepository;
        this.voyagePublicService = voyagePublicService;
        this.billetPdfService = billetPdfService;
        this.delaiAnnulationHeures = delaiAnnulationHeures;
        this.retenuePourcentage = retenuePourcentage;
    }

    public BilletDto consulter(String code) {
        return construireDto(billetParCode(code));
    }

    public byte[] pdf(String code) {
        Billet billet = billetParCode(code);
        return billetPdfService.generer(billet);
    }

    /** RG9 : annulation possible jusqu'à 2 h avant le départ, remboursement moins 5 %. */
    @Transactional
    public AnnulationDto annuler(String code) {
        Billet billet = billetParCode(code);
        if (billet.getStatut() != StatutBillet.VALIDE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BILLET_INVALIDE",
                    "Ce billet ne peut plus être annulé.");
        }

        Reservation reservation = reservationRepository.findById(billet.getReservationId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE",
                        "Réservation du billet introuvable."));
        Voyage voyage = voyageRepository.findById(reservation.getVoyageId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Voyage introuvable."));

        LocalDateTime limite = voyage.getDateHeureDepart().minusHours(delaiAnnulationHeures);
        if (!LocalDateTime.now().isBefore(limite)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ANNULATION_TARDIVE",
                    "L'annulation n'est plus possible à moins de " + delaiAnnulationHeures
                            + " h du départ.");
        }

        int montant = (int) Math.round(reservation.getMontant() * (100.0 - retenuePourcentage) / 100.0);
        Remboursement remboursement = new Remboursement();
        remboursement.setReservationId(reservation.getId());
        remboursement.setMontant(montant);
        remboursement.setMotif("Annulation par le client");
        remboursement.setStatut(StatutRemboursement.DEMANDE);
        remboursement.setCreeLe(LocalDateTime.now());
        remboursement = remboursementRepository.save(remboursement);

        billet.setStatut(StatutBillet.ANNULE);
        billetRepository.save(billet);

        reservation.setStatut(StatutReservation.ANNULEE);
        reservationRepository.save(reservation);
        voyageRepository.libererUnePlace(voyage.getId());
        voyageRepository.rouvrirSiPlaces(voyage.getId());

        return new AnnulationDto(new RemboursementDto(
                remboursement.getMontant(),
                remboursement.getStatut().name()));
    }

    public BilletDto construireDto(Billet billet) {
        Reservation reservation = reservationRepository.findById(billet.getReservationId()).orElse(null);
        Client client = reservation == null ? null
                : clientRepository.findById(reservation.getClientId()).orElse(null);
        Voyage voyage = reservation == null ? null
                : voyageRepository.findById(reservation.getVoyageId()).orElse(null);

        BilletDto.Client clientDto = client == null ? null
                : new BilletDto.Client(client.getNom(), client.getPrenom());
        return new BilletDto(
                billet.getCodeUnique(),
                billet.getStatut() == null ? null : billet.getStatut().name(),
                billet.getValideJusquA(),
                clientDto,
                voyage == null ? null : voyagePublicService.resumer(voyage));
    }

    public Billet billetParCode(String code) {
        if (code == null || code.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Le code du billet est obligatoire.");
        }
        return billetRepository.findByCodeUnique(code.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Billet introuvable."));
    }
}
