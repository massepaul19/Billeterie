package cm.billetterie.service;

import cm.billetterie.dto.PaiementDto;
import cm.billetterie.dto.PaiementRequete;
import cm.billetterie.entity.Agence;
import cm.billetterie.entity.Billet;
import cm.billetterie.entity.Client;
import cm.billetterie.entity.Paiement;
import cm.billetterie.entity.Rappel;
import cm.billetterie.entity.Reservation;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.CanalRappel;
import cm.billetterie.entity.enums.StatutBillet;
import cm.billetterie.entity.enums.StatutPaiement;
import cm.billetterie.entity.enums.StatutReservation;
import cm.billetterie.exception.ApiException;
import cm.billetterie.payment.PaiementProvider;
import cm.billetterie.payment.PaiementResultat;
import cm.billetterie.repository.AgenceRepository;
import cm.billetterie.repository.BilletRepository;
import cm.billetterie.repository.ClientRepository;
import cm.billetterie.repository.PaiementRepository;
import cm.billetterie.repository.RappelRepository;
import cm.billetterie.repository.ReservationRepository;
import cm.billetterie.repository.VoyageRepository;
import cm.billetterie.util.CodeBilletGenerator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logique métier du module Paiement (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 2
 */
@Service
public class PaiementService {

    private final ReservationRepository reservationRepository;
    private final PaiementRepository paiementRepository;
    private final BilletRepository billetRepository;
    private final VoyageRepository voyageRepository;
    private final ClientRepository clientRepository;
    private final AgenceRepository agenceRepository;
    private final RappelRepository rappelRepository;
    private final ReservationService reservationService;
    private final Map<String, PaiementProvider> fournisseurs;
    private final ObjectProvider<CommissionService> commissionService;
    private final String delaisRappelParDefaut;

    public PaiementService(ReservationRepository reservationRepository,
                           PaiementRepository paiementRepository,
                           BilletRepository billetRepository,
                           VoyageRepository voyageRepository,
                           ClientRepository clientRepository,
                           AgenceRepository agenceRepository,
                           RappelRepository rappelRepository,
                           ReservationService reservationService,
                           Map<String, PaiementProvider> fournisseurs,
                           ObjectProvider<CommissionService> commissionService,
                           @Value("${billetterie.rappels.delais-heures:24,2}") String delaisRappelParDefaut) {
        this.reservationRepository = reservationRepository;
        this.paiementRepository = paiementRepository;
        this.billetRepository = billetRepository;
        this.voyageRepository = voyageRepository;
        this.clientRepository = clientRepository;
        this.agenceRepository = agenceRepository;
        this.rappelRepository = rappelRepository;
        this.reservationService = reservationService;
        this.fournisseurs = fournisseurs;
        this.commissionService = commissionService;
        this.delaisRappelParDefaut = delaisRappelParDefaut;
    }

    @Transactional
    public PaiementDto payer(PaiementRequete requete) {
        validerRequete(requete);

        Reservation reservation = reservationRepository.findById(requete.reservationId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE",
                        "Réservation introuvable."));

        if (reservation.getStatut() == StatutReservation.EXPIREE) {
            throw expiration();
        }
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new ApiException(HttpStatus.CONFLICT, "RESERVATION_ANNULEE", "Cette réservation est annulée.");
        }
        if (reservation.getStatut() == StatutReservation.EN_ATTENTE
                && reservation.getExpireA() != null
                && !reservation.getExpireA().isAfter(LocalDateTime.now())) {
            reservationService.expirer(reservation);
            throw expiration();
        }

        if (reservation.getStatut() == StatutReservation.PAYEE) {
            return dejaPayee(reservation);
        }

        String nomFournisseur = requete.fournisseur() == null || requete.fournisseur().isBlank()
                ? "SIMULE"
                : requete.fournisseur().trim().toUpperCase(Locale.ROOT);
        PaiementProvider fournisseur = fournisseurs.get(nomFournisseur);
        if (fournisseur == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Fournisseur de paiement inconnu.");
        }

        PaiementResultat resultat;
        try {
            resultat = fournisseur.payer(reservation, requete.telephonePaiement(), requete.operateur());
        } catch (UnsupportedOperationException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Ce fournisseur de paiement est indisponible.");
        }

        Paiement paiement = new Paiement();
        paiement.setReservationId(reservation.getId());
        paiement.setFournisseur(cm.billetterie.entity.enums.FournisseurPaiement.valueOf(nomFournisseur));
        paiement.setReference(resultat == null ? null : resultat.reference());
        paiement.setMontant(reservation.getMontant());
        paiement.setStatut(resultat == null ? StatutPaiement.ECHEC : resultat.statut());
        paiement.setCreeLe(LocalDateTime.now());
        paiement = paiementRepository.save(paiement);

        if (paiement.getStatut() != StatutPaiement.REUSSI) {
            return new PaiementDto(paiement.getId(), paiement.getStatut().name(), paiement.getReference(),
                    reservation.getStatut().name(), null);
        }

        reservation.setStatut(StatutReservation.PAYEE);
        reservationRepository.save(reservation);
        commissionService.ifAvailable(service -> service.enregistrer(reservation));

        Voyage voyage = voyageRepository.findById(reservation.getVoyageId()).orElse(null);
        Billet billet = new Billet();
        billet.setReservationId(reservation.getId());
        billet.setCodeUnique(codeUnique());
        billet.setStatut(StatutBillet.VALIDE);
        billet.setValideJusquA(voyage == null ? null : voyage.getDateHeureDepart());
        billet.setReutilise(false);
        billet = billetRepository.save(billet);

        programmerRappels(billet, reservation, voyage);

        return new PaiementDto(paiement.getId(), paiement.getStatut().name(), paiement.getReference(),
                reservation.getStatut().name(), billet.getCodeUnique());
    }

    private PaiementDto dejaPayee(Reservation reservation) {
        Paiement paiement = paiementRepository
                .findFirstByReservationIdAndStatutOrderByIdDesc(reservation.getId(), StatutPaiement.REUSSI)
                .orElse(null);
        String code = billetRepository.findByReservationId(reservation.getId())
                .map(Billet::getCodeUnique)
                .orElse(null);
        return new PaiementDto(
                paiement == null ? null : paiement.getId(),
                StatutPaiement.REUSSI.name(),
                paiement == null ? null : paiement.getReference(),
                reservation.getStatut().name(),
                code);
    }

    private void programmerRappels(Billet billet, Reservation reservation, Voyage voyage) {
        if (voyage == null || voyage.getDateHeureDepart() == null) {
            return;
        }
        Client client = clientRepository.findById(reservation.getClientId()).orElse(null);
        if (client == null || client.getEmail() == null || client.getEmail().isBlank()) {
            return;
        }

        Agence agence = agenceRepository.findById(voyage.getAgenceId()).orElse(null);
        String delais = agence == null || agence.getDelaisRappelHeures() == null || agence.getDelaisRappelHeures().isBlank()
                ? delaisRappelParDefaut
                : agence.getDelaisRappelHeures();

        LocalDateTime maintenant = LocalDateTime.now();
        for (String valeur : delais.split(",")) {
            try {
                long heures = Long.parseLong(valeur.trim());
                if (heures <= 0) {
                    continue;
                }
                LocalDateTime envoi = voyage.getDateHeureDepart().minusHours(heures);
                if (!envoi.isAfter(maintenant)) {
                    continue;
                }
                Rappel rappel = new Rappel();
                rappel.setBilletId(billet.getId());
                rappel.setEnvoyerA(envoi);
                rappel.setCanal(CanalRappel.EMAIL);
                rappel.setEnvoye(false);
                rappelRepository.save(rappel);
            } catch (NumberFormatException ignore) {
                // Un délai invalide est simplement ignoré : le paiement ne doit pas échouer pour cela.
            }
        }
    }

    private String codeUnique() {
        for (int i = 0; i < 20; i++) {
            String code = CodeBilletGenerator.nouveauCode();
            if (!billetRepository.existsByCodeUnique(code)) {
                return code;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE",
                "Impossible de générer un code de billet unique.");
    }

    private void validerRequete(PaiementRequete requete) {
        if (requete == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Le corps de la requête est obligatoire.");
        }
        if (requete.reservationId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "La réservation est obligatoire.");
        }
    }

    private ApiException expiration() {
        return new ApiException(HttpStatus.CONFLICT, "RESERVATION_EXPIREE", "Cette réservation a expiré.");
    }
}
