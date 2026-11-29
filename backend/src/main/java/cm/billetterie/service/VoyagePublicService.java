package cm.billetterie.service;

import cm.billetterie.dto.PageResultat;
import cm.billetterie.dto.VoyageResumeDto;
import cm.billetterie.entity.Agence;
import cm.billetterie.entity.Gare;
import cm.billetterie.entity.SynonymeRecherche;
import cm.billetterie.entity.Trajet;
import cm.billetterie.entity.Vehicule;
import cm.billetterie.entity.Ville;
import cm.billetterie.entity.Voyage;
import cm.billetterie.entity.enums.StatutVoyage;
import cm.billetterie.entity.enums.TypeVehicule;
import cm.billetterie.exception.ApiException;
import cm.billetterie.repository.AgenceRepository;
import cm.billetterie.repository.GareRepository;
import cm.billetterie.repository.SynonymeRechercheRepository;
import cm.billetterie.repository.TrajetRepository;
import cm.billetterie.repository.VehiculeRepository;
import cm.billetterie.repository.VilleRepository;
import cm.billetterie.repository.VoyageRepository;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Logique métier du module VoyagePublic (règles : docs/REGLES_GESTION.md).
 * Propriétaire : Back B (Patricia) - Sprint 1
 */
@Service
public class VoyagePublicService {

    private static final int TAILLE_MAX = 100;
    private static final double DISTANCE_INCONNUE = Double.MAX_VALUE;

    private final VoyageRepository voyageRepository;
    private final AgenceRepository agenceRepository;
    private final TrajetRepository trajetRepository;
    private final GareRepository gareRepository;
    private final VilleRepository villeRepository;
    private final VehiculeRepository vehiculeRepository;
    private final SynonymeRechercheRepository synonymeRepository;
    private final UrlFichierService urlFichierService;

    public VoyagePublicService(VoyageRepository voyageRepository,
                               AgenceRepository agenceRepository,
                               TrajetRepository trajetRepository,
                               GareRepository gareRepository,
                               VilleRepository villeRepository,
                               VehiculeRepository vehiculeRepository,
                               SynonymeRechercheRepository synonymeRepository,
                               UrlFichierService urlFichierService) {
        this.voyageRepository = voyageRepository;
        this.agenceRepository = agenceRepository;
        this.trajetRepository = trajetRepository;
        this.gareRepository = gareRepository;
        this.villeRepository = villeRepository;
        this.vehiculeRepository = vehiculeRepository;
        this.synonymeRepository = synonymeRepository;
        this.urlFichierService = urlFichierService;
    }

    /**
     * RG5, RG18, RG21 : recherche publique sans jamais exposer places_restantes ni enregistrer
     * la position du voyageur.
     */
    public PageResultat<VoyageResumeDto> rechercher(String depart,
                                                    String destination,
                                                    String dateDebut,
                                                    String dateFin,
                                                    String heure,
                                                    String type,
                                                    String clim,
                                                    String wifi,
                                                    String q,
                                                    Double latitude,
                                                    Double longitude,
                                                    int page,
                                                    int taille) {
        validerPagination(page, taille);

        LocalDateTime maintenant = LocalDateTime.now();
        LocalDateTime debut = analyserDateDebut(dateDebut);
        LocalDateTime fin = analyserDateFin(dateFin);
        Integer minutesDemandees = analyserHeure(heure);
        TypeVehicule typeDemande = analyserType(type);
        Boolean climDemandee = analyserBooleen(clim, "clim");
        Boolean wifiDemande = analyserBooleen(wifi, "wifi");

        Map<String, String> synonymes = synonymeRepository.findAll().stream()
                .collect(Collectors.toMap(s -> normaliser(s.getMot()), SynonymeRecherche::getCritere,
                        (a, b) -> a, HashMap::new));

        String departNormalise = normaliserSiPresent(depart);
        String destinationNormalisee = normaliserSiPresent(destination);
        List<String> jetons = jetons(q);

        List<Candidat> candidats = new ArrayList<>();
        for (Object[] ligne : voyageRepository.rechercherCandidats()) {
            Candidat candidat = versCandidat(ligne);
            VoyageResumeDto voyage = candidat.voyage();

            if (!voyage.dateHeureDepart().isAfter(maintenant)) {
                continue;
            }
            if (debut != null && voyage.dateHeureDepart().isBefore(debut)) {
                continue;
            }
            if (fin != null && voyage.dateHeureDepart().isAfter(fin)) {
                continue;
            }
            if (departNormalise != null && !normaliser(voyage.depart().ville()).contains(departNormalise)) {
                continue;
            }
            if (destinationNormalisee != null
                    && !normaliser(voyage.arrivee().ville()).contains(destinationNormalisee)) {
                continue;
            }
            if (typeDemande != null && !typeDemande.name().equals(voyage.vehicule().type())) {
                continue;
            }
            if (climDemandee != null && !climDemandee.equals(Boolean.TRUE.equals(voyage.vehicule().clim()))) {
                continue;
            }
            if (wifiDemande != null && !wifiDemande.equals(Boolean.TRUE.equals(voyage.vehicule().wifi()))) {
                continue;
            }
            if (!correspondAuTexteLibre(jetons, synonymes, voyage, candidat.texteRecherche())) {
                continue;
            }
            candidats.add(candidat);
        }

        Comparator<Candidat> comparateur;
        if (minutesDemandees != null) {
            comparateur = Comparator
                    .comparingInt((Candidat c) -> ecartHeureMinutes(c.voyage().dateHeureDepart(), minutesDemandees))
                    .thenComparing(c -> c.voyage().dateHeureDepart());
        } else {
            comparateur = Comparator.comparing(c -> c.voyage().dateHeureDepart());
        }

        if (latitude != null && longitude != null) {
            comparateur = comparateur.thenComparingDouble(c -> distanceKm(latitude, longitude,
                    c.latitudeDepart(), c.longitudeDepart()));
        }

        List<VoyageResumeDto> resultats = candidats.stream()
                .sorted(comparateur)
                .map(Candidat::voyage)
                .toList();

        return PageResultat.de(resultats, page, taille, page, taille);
    }

    /** GET /api/voyages/{id} : même objet que dans la liste, 404 si absent ou non public (RG5). */
    public VoyageResumeDto detail(Long id) {
        Voyage voyage = voyageRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Voyage introuvable."));
        Agence agence = agenceRepository.findById(voyage.getAgenceId()).orElse(null);
        boolean visible = Boolean.TRUE.equals(agence == null ? null : agence.getActif())
                && voyage.getStatut() == StatutVoyage.PROGRAMME
                && voyage.getPlacesRestantes() != null
                && voyage.getPlacesRestantes() > 0
                && voyage.getDateHeureDepart().isAfter(LocalDateTime.now());
        if (!visible) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", "Voyage introuvable.");
        }
        return resumer(voyage);
    }

    /** Construit l'objet public d'un voyage (utilisé aussi par le billet). */
    public VoyageResumeDto resumer(Voyage voyage) {
        Agence agence = agenceRepository.findById(voyage.getAgenceId()).orElse(null);
        Trajet trajet = trajetRepository.findById(voyage.getTrajetId()).orElse(null);
        Gare gareDepart = trajet == null ? null : gareRepository.findById(trajet.getGareDepartId()).orElse(null);
        Gare gareArrivee = trajet == null ? null : gareRepository.findById(trajet.getGareArriveeId()).orElse(null);
        Vehicule vehicule = vehiculeRepository.findById(voyage.getVehiculeId()).orElse(null);

        VoyageResumeDto.Agence agenceDto = agence == null ? null : new VoyageResumeDto.Agence(
                agence.getId(),
                agence.getNom(),
                urlFichierService.complet(agence.getLogo()),
                agence.getSlogan());
        VoyageResumeDto.Lieu depart = lieu(gareDepart);
        VoyageResumeDto.Lieu arrivee = lieu(gareArrivee);
        VoyageResumeDto.Vehicule vehiculeDto = vehicule == null ? null : new VoyageResumeDto.Vehicule(
                vehicule.getType() == null ? null : vehicule.getType().name(),
                Boolean.TRUE.equals(vehicule.getClim()),
                Boolean.TRUE.equals(vehicule.getWifi()),
                urlFichierService.complet(vehicule.getImage()));

        return new VoyageResumeDto(
                voyage.getId(),
                agenceDto,
                depart,
                arrivee,
                voyage.getDateHeureDepart(),
                trajet == null ? null : trajet.getDureeEstimeeMin(),
                voyage.getPrix(),
                vehiculeDto);
    }

    private VoyageResumeDto.Lieu lieu(Gare gare) {
        if (gare == null) {
            return null;
        }
        String ville = villeRepository.findById(gare.getVilleId()).map(Ville::getNom).orElse(null);
        return new VoyageResumeDto.Lieu(ville, gare.getNom(), gare.getQuartier());
    }

    private Candidat versCandidat(Object[] l) {
        VoyageResumeDto dto = new VoyageResumeDto(
                identifiant(l[0]),
                new VoyageResumeDto.Agence(identifiant(l[3]), texte(l[4]), urlFichierService.complet(texte(l[5])), texte(l[6])),
                new VoyageResumeDto.Lieu(texte(l[7]), texte(l[8]), texte(l[9])),
                new VoyageResumeDto.Lieu(texte(l[12]), texte(l[13]), texte(l[14])),
                date(l[1]),
                entier(l[15]),
                entier(l[2]),
                new VoyageResumeDto.Vehicule(texte(l[16]), booleen(l[17]), booleen(l[18]),
                        urlFichierService.complet(texte(l[19]))));

        String texteRecherche = normaliser(String.join(" ",
                valeur(dto.agence() == null ? null : dto.agence().nom()),
                valeur(dto.agence() == null ? null : dto.agence().slogan()),
                valeur(dto.depart().ville()), valeur(dto.depart().gare()), valeur(dto.depart().quartier()),
                valeur(dto.arrivee().ville()), valeur(dto.arrivee().gare()), valeur(dto.arrivee().quartier())));
        return new Candidat(dto, reel(l[10]), reel(l[11]), texteRecherche);
    }

    private boolean correspondAuTexteLibre(List<String> jetons,
                                           Map<String, String> synonymes,
                                           VoyageResumeDto voyage,
                                           String texteRecherche) {
        if (jetons.isEmpty()) {
            return true;
        }
        for (String jeton : jetons) {
            String critere = synonymes.get(jeton);
            if (critere != null) {
                if (!correspondAuCritere(critere, voyage)) {
                    return false;
                }
            } else if (!texteRecherche.contains(jeton)) {
                return false;
            }
        }
        return true;
    }

    private boolean correspondAuCritere(String critere, VoyageResumeDto voyage) {
        return switch (critere) {
            case "CLIM" -> Boolean.TRUE.equals(voyage.vehicule().clim());
            case "WIFI" -> Boolean.TRUE.equals(voyage.vehicule().wifi());
            case "VIP" -> "VIP".equals(voyage.vehicule().type());
            default -> true;
        };
    }

    private List<String> jetons(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        return List.of(normaliser(q).split("\\s+")).stream()
                .filter(j -> !j.isBlank())
                .toList();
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

    private LocalDateTime analyserDateDebut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            String texte = valeur.trim();
            if (texte.length() <= 10) {
                return LocalDate.parse(texte).atStartOfDay();
            }
            return LocalDateTime.parse(texte.replace(' ', 'T'));
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION",
                    "dateDebut invalide (attendu : yyyy-MM-dd ou ISO-8601).");
        }
    }

    private LocalDateTime analyserDateFin(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            String texte = valeur.trim();
            if (texte.length() <= 10) {
                return LocalDate.parse(texte).atTime(LocalTime.MAX);
            }
            return LocalDateTime.parse(texte.replace(' ', 'T'));
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION",
                    "dateFin invalide (attendu : yyyy-MM-dd ou ISO-8601).");
        }
    }

    private Integer analyserHeure(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String[] parties = valeur.trim().split(":");
        try {
            if (parties.length < 2) {
                throw new NumberFormatException();
            }
            int heures = Integer.parseInt(parties[0]);
            int minutes = Integer.parseInt(parties[1]);
            if (heures < 0 || heures > 23 || minutes < 0 || minutes > 59) {
                throw new NumberFormatException();
            }
            return heures * 60 + minutes;
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "heure invalide (attendu : HH:mm).");
        }
    }

    private TypeVehicule analyserType(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return TypeVehicule.valueOf(valeur.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "type invalide (SIMPLE ou VIP).");
        }
    }

    private Boolean analyserBooleen(String valeur, String nom) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String normalisee = valeur.trim().toLowerCase(Locale.ROOT);
        return switch (normalisee) {
            case "true", "1", "oui", "yes" -> true;
            case "false", "0", "non", "no" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION",
                    nom + " invalide (true ou false).");
        };
    }

    private int ecartHeureMinutes(LocalDateTime depart, int minutesDemandees) {
        int minutes = depart.toLocalTime().getHour() * 60 + depart.toLocalTime().getMinute();
        int ecart = Math.abs(minutes - minutesDemandees);
        return Math.min(ecart, 24 * 60 - ecart);
    }

    private double distanceKm(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            return DISTANCE_INCONNUE;
        }
        double rayon = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return rayon * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private String normaliserSiPresent(String valeur) {
        return valeur == null || valeur.isBlank() ? null : normaliser(valeur);
    }

    static String normaliser(String valeur) {
        if (valeur == null) {
            return "";
        }
        String sansAccents = Normalizer.normalize(valeur, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT).trim();
    }

    private String valeur(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }

    private Integer entier(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof Number nombre) {
            return nombre.intValue();
        }
        try {
            return Integer.valueOf(valeur.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long identifiant(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof Number nombre) {
            return nombre.longValue();
        }
        try {
            return Long.valueOf(valeur.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Double reel(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof Number nombre) {
            return nombre.doubleValue();
        }
        try {
            return Double.valueOf(valeur.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Boolean booleen(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof Boolean b) {
            return b;
        }
        if (valeur instanceof Number nombre) {
            return nombre.intValue() != 0;
        }
        return Boolean.valueOf(valeur.toString());
    }

    private LocalDateTime date(Object valeur) {
        if (valeur == null) {
            return null;
        }
        if (valeur instanceof LocalDateTime date) {
            return date;
        }
        if (valeur instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        String texte = valeur.toString().replace(' ', 'T');
        try {
            return LocalDateTime.parse(texte);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(texte).atStartOfDay();
            } catch (DateTimeParseException ignore) {
                return null;
            }
        }
    }

    private record Candidat(VoyageResumeDto voyage, Double latitudeDepart, Double longitudeDepart,
                            String texteRecherche) {
    }
}
