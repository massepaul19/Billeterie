package cm.billetterie.service;

import cm.billetterie.entity.Billet;
import org.springframework.stereotype.Service;

@Service
public class BilletPdfService {

    // TODO (Back A, Sprint 2) : PDF avec OpenPDF (logo de l'agence, voyage, statut) + QR code ZXing
    //   contenant uniquement le code unique du billet.
    public byte[] generer(Billet billet) {
        throw new UnsupportedOperationException("TODO (Back A, A11) : génération du PDF du billet");
    }
}
