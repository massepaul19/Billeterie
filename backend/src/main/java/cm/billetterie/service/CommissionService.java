package cm.billetterie.service;

import cm.billetterie.entity.Reservation;

/**
 * Point d'intégration avec le module Commissions (Back A - A9).
 * Le paiement réussit (B9) appelle cette interface ; l'implémentation calcule et enregistre la
 * commission de la réservation payée.
 */
public interface CommissionService {

    void enregistrer(Reservation reservation);
}
