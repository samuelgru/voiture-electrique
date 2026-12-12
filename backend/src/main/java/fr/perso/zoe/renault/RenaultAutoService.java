package fr.perso.zoe.renault;

import fr.perso.zoe.model.Lieu;
import fr.perso.zoe.model.Recharge;
import fr.perso.zoe.model.ReleveKm;
import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.renault.RenaultClient.ChargeRenault;
import fr.perso.zoe.renault.RenaultClient.VehiculeRenault;
import fr.perso.zoe.repository.RechargeRepository;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.service.SynchroService;
import fr.perso.zoe.service.VehiculeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Relevés automatiques depuis la Zoé (via le sidecar MyRenault) :
 * <ul>
 *   <li><b>kilométrage</b> : un relevé daté du 1er du mois, pris dans les premiers jours du mois s'il n'existe pas,
 *       et un relevé hebdomadaire (dimanche) qui tient à jour le kilométrage actuel ;</li>
 *   <li><b>recharges</b> : les recharges terminées sont ajoutées (lieu Maison) sauf si une recharge existante
 *       chevauche la même période. Une recharge saisie à la main n'est jamais modifiée ni doublée.</li>
 * </ul>
 * Les dates de Renault sont en UTC : elles sont converties en heure locale avant enregistrement (calcul HC/HP).
 */
@Service
public class RenaultAutoService {

    private static final Logger log = LoggerFactory.getLogger(RenaultAutoService.class);
    /** Au-delà de ce jour du mois, le kilométrage lu ne représente plus le « 1er » : on ne l'enregistre pas. */
    static final int DERNIER_JOUR_RELEVE = 3;
    /** Consommation essence de référence d'un véhicule créé automatiquement (comparaison), à ajuster ensuite. */
    static final double CONSO_ESSENCE_PAR_DEFAUT = 5.0;

    private final RenaultClient client;
    private final RenaultProperties props;
    private final RechargeRepository rechargeRepository;
    private final ReleveKmRepository releveRepository;
    private final VehiculeService vehicules;
    private final SynchroService synchro;
    private final Clock horloge;

    @Autowired
    public RenaultAutoService(RenaultClient client, RenaultProperties props, RechargeRepository rechargeRepository,
                              ReleveKmRepository releveRepository, VehiculeService vehicules, SynchroService synchro,
                              @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this(client, props, rechargeRepository, releveRepository, vehicules, synchro, Clock.system(ZoneId.of(zone)));
    }

    RenaultAutoService(RenaultClient client, RenaultProperties props, RechargeRepository rechargeRepository,
                       ReleveKmRepository releveRepository, VehiculeService vehicules, SynchroService synchro, Clock horloge) {
        this.client = client;
        this.props = props;
        this.rechargeRepository = rechargeRepository;
        this.releveRepository = releveRepository;
        this.vehicules = vehicules;
        this.synchro = synchro;
        this.horloge = horloge;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void auDemarrage() {
        releverKilometrage();
        importerRecharges();
    }

    @Scheduled(cron = "${zoe.renault.cron-km:0 15 6 * * *}", zone = "${zoe.timezone:Europe/Paris}")
    public void kilometragePlanifie() {
        releverKilometrage();
    }

    @Scheduled(cron = "${zoe.renault.cron-km-hebdo:0 30 6 * * SUN}", zone = "${zoe.timezone:Europe/Paris}")
    public void kilometrageHebdoPlanifie() {
        releverKilometrageHebdo();
    }

    @Scheduled(cron = "${zoe.renault.cron-recharges:0 0 10 * * *}", zone = "${zoe.timezone:Europe/Paris}")
    public void rechargesPlanifie() {
        importerRecharges();
    }

    /** Relevé du 1er du mois pour chaque véhicule du compte ; l'échec d'un véhicule ne bloque pas les autres. */
    public boolean releverKilometrage() {
        boolean releve = false;
        for (Vehicule v : vehiculesSuivis()) {
            releve |= releverKilometrage(v);
        }
        return releve;
    }

    /** Relevé hebdomadaire pour chaque véhicule du compte. */
    public boolean releverKilometrageHebdo() {
        boolean releve = false;
        for (Vehicule v : vehiculesSuivis()) {
            releve |= releverKilometrageHebdo(v);
        }
        return releve;
    }

    /** Import des recharges de chaque véhicule du compte. @return nombre total de recharges ajoutées */
    public int importerRecharges() {
        int ajoutees = 0;
        for (Vehicule v : vehiculesSuivis()) {
            ajoutees += importerRecharges(v);
        }
        return ajoutees;
    }

    /** Véhicules reliés au compte MyRenault (ceux qui ont un VIN), après avoir créé ceux qui manquaient. */
    private List<Vehicule> vehiculesSuivis() {
        if (!props.estActif()) {
            return List.of();
        }
        decouvrirVehicules();
        return vehicules.lister().stream().filter(v -> v.getVin() != null).toList();
    }

    private static boolean possedeUnVin(Vehicule vehicule) {
        return vehicule.getVin() != null;
    }

    /**
     * Rapproche les véhicules du compte MyRenault de ceux de l'application, d'après le VIN :
     * <ul>
     *   <li>un véhicule sans VIN et un seul véhicule inconnu côté Renault : c'est le même, le VIN est rattaché
     *       (cas du véhicule existant avant la gestion de plusieurs véhicules) ;</li>
     *   <li>sinon, chaque véhicule Renault inconnu est créé (suivi à partir d'aujourd'hui, kilométrage actuel du compteur).
     *       S'il reste un véhicule sans VIN alors que plusieurs véhicules sont inconnus, rien n'est créé : le rapprochement
     *       serait ambigu et dupliquerait un véhicule existant (renseigner son VIN, ou limiter RENAULT_VIN).</li>
     * </ul>
     * N'échoue jamais : l'indisponibilité de Renault est journalisée et les véhicules déjà reliés restent traités.
     *
     * @return nombre de véhicules créés ou rattachés
     */
    public int decouvrirVehicules() {
        if (!props.estActif()) {
            return 0;
        }
        try {
            List<VehiculeRenault> distants = client.vehicules();
            List<Vehicule> connus = vehicules.lister();
            Set<String> vinsConnus = connus.stream().map(Vehicule::getVin).filter(Objects::nonNull)
                    .map(String::toUpperCase).collect(Collectors.toSet());
            List<VehiculeRenault> inconnus = distants.stream()
                    .filter(d -> d.vin() != null && !vinsConnus.contains(d.vin().toUpperCase())).toList();
            List<Vehicule> sansVin = connus.stream().filter(v -> v.getVin() == null).toList();
            if (inconnus.isEmpty()) {
                return 0;
            }
            if (sansVin.size() == 1 && inconnus.size() == 1) {
                Vehicule v = sansVin.get(0);
                v.setVin(inconnus.get(0).vin());
                vehicules.enregistrer(v);
                log.info("Véhicule « {} » rattaché au VIN Renault {}", v.getNom(), v.getVin());
                return 1;
            }
            if (!sansVin.isEmpty()) {
                log.warn("{} véhicule(s) Renault inconnu(s) mais {} véhicule(s) sans VIN dans l'application : rapprochement ambigu, "
                        + "renseigner le VIN du véhicule concerné ou limiter RENAULT_VIN", inconnus.size(), sansVin.size());
                return 0;
            }
            int crees = 0;
            for (VehiculeRenault d : inconnus) {
                try {
                    creerDepuisRenault(d);
                    crees++;
                } catch (Exception e) {
                    log.warn("Création du véhicule Renault {} impossible ({})", d.vin(), e.toString());
                }
            }
            return crees;
        } catch (Exception e) {
            log.warn("Découverte des véhicules Renault impossible ({}), les véhicules déjà reliés restent traités", e.toString());
            return 0;
        }
    }

    private void creerDepuisRenault(VehiculeRenault d) {
        Double km = null;
        try {
            km = client.kilometrage(d.vin());
        } catch (Exception e) {
            log.info("Kilométrage initial de {} indisponible ({}) : compteur de départ à 0, à corriger", d.vin(), e.toString());
        }
        Vehicule v = new Vehicule();
        v.setNom(nomPour(d));
        v.setVin(d.vin());
        v.setContratDebut(LocalDate.now(horloge).withDayOfMonth(1));
        v.setKmDebut(km != null && km > 0 ? (int) Math.round(km) : 0);
        v.setConsoEssenceL100(CONSO_ESSENCE_PAR_DEFAUT);
        vehicules.creer(v);
        log.info("Véhicule « {} » créé depuis le compte Renault (VIN {}, compteur de départ {} km)", v.getNom(), v.getVin(), v.getKmDebut());
    }

    private static String nomPour(VehiculeRenault d) {
        String nom = Stream.of(d.brand(), d.model()).filter(x -> x != null && !x.isBlank()).collect(Collectors.joining(" "));
        return nom.isBlank() ? "Véhicule " + d.vin().substring(d.vin().length() - 4) : nom;
    }

    /** @return true si un relevé a été enregistré */
    public boolean releverKilometrage(Vehicule vehicule) {
        if (!props.estActif() || !possedeUnVin(vehicule)) {
            return false;
        }
        try {
            Long vehiculeId = vehicule.getId();
            LocalDate aujourdhui = LocalDate.now(horloge);
            LocalDate premier = aujourdhui.withDayOfMonth(1);
            if (aujourdhui.getDayOfMonth() > DERNIER_JOUR_RELEVE) {
                return false;
            }
            List<ReleveKm> releves = releveRepository.findAllByVehiculeIdOrderByDateReleveAsc(vehiculeId);
            if (releves.stream().anyMatch(r -> r.getDateReleve().equals(premier))) {
                return false;
            }
            Double km = client.kilometrage(vehicule.getVin());
            if (km == null || km <= 0) {
                log.warn("[{}] Kilométrage Renault indisponible, nouvel essai au prochain passage", vehicule.getNom());
                synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Kilométrage indisponible chez Renault");
                return false;
            }
            int valeur = (int) Math.round(km);
            int dernier = releves.stream().filter(r -> r.getDateReleve().isBefore(premier))
                    .mapToInt(ReleveKm::getKilometrage).max().orElse(0);
            if (valeur < dernier) {
                log.warn("[{}] Kilométrage Renault ({}) inférieur au dernier relevé ({}) : ignoré", vehicule.getNom(), valeur, dernier);
                synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Kilométrage Renault (" + valeur + " km) inférieur au dernier relevé : ignoré");
                return false;
            }
            releveRepository.save(new ReleveKm(vehiculeId, premier, valeur));
            log.info("[{}] Kilométrage relevé au {} : {} km (Renault)", vehicule.getNom(), premier, valeur);
            synchro.succes(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Relevé du " + premier + " enregistré : " + valeur + " km");
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        } catch (Exception e) {
            log.warn("[{}] Relevé du kilométrage Renault impossible ({}), nouvel essai au prochain passage", vehicule.getNom(), e.toString());
            synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Relevé impossible : " + e.getMessage());
            return false;
        }
    }

    /**
     * Relevé hebdomadaire, daté d'aujourd'hui : met à jour le « km actuel » et la date du dernier relevé.
     * La synthèse prend le premier relevé de chaque mois comme kilométrage de début de mois : si le mois n'a encore
     * aucun relevé (celui du 1er a manqué), on n'en crée pas, il deviendrait à tort le début de mois.
     *
     * @return true si un relevé a été enregistré
     */
    public boolean releverKilometrageHebdo(Vehicule vehicule) {
        if (!props.estActif() || !possedeUnVin(vehicule)) {
            return false;
        }
        try {
            Long vehiculeId = vehicule.getId();
            LocalDate aujourdhui = LocalDate.now(horloge);
            List<ReleveKm> releves = releveRepository.findAllByVehiculeIdOrderByDateReleveAsc(vehiculeId);
            if (releves.stream().anyMatch(r -> r.getDateReleve().equals(aujourdhui))) {
                synchro.succes(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Kilométrage déjà relevé aujourd'hui");
                return false;
            }
            if (releves.stream().noneMatch(r -> YearMonth.from(r.getDateReleve()).equals(YearMonth.from(aujourdhui)))) {
                log.warn("[{}] Relevé hebdomadaire ignoré : aucun relevé en {} (celui du 1er manque, à saisir à la main)", vehicule.getNom(),
                        YearMonth.from(aujourdhui));
                synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Aucun relevé ce mois-ci : le relevé du 1er est à saisir à la main");
                return false;
            }
            Double km = client.kilometrage(vehicule.getVin());
            if (km == null || km <= 0) {
                log.warn("[{}] Kilométrage Renault indisponible, nouvel essai au prochain passage", vehicule.getNom());
                synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Kilométrage indisponible chez Renault");
                return false;
            }
            int valeur = (int) Math.round(km);
            int dernier = releves.stream().mapToInt(ReleveKm::getKilometrage).max().orElse(0);
            if (valeur < dernier) {
                log.warn("[{}] Kilométrage Renault ({}) inférieur au dernier relevé ({}) : ignoré", vehicule.getNom(), valeur, dernier);
                synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Kilométrage Renault (" + valeur + " km) inférieur au dernier relevé : ignoré");
                return false;
            }
            releveRepository.save(new ReleveKm(vehiculeId, aujourdhui, valeur));
            log.info("[{}] Kilométrage relevé au {} : {} km (Renault, hebdomadaire)", vehicule.getNom(), aujourdhui, valeur);
            synchro.succes(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Relevé enregistré : " + valeur + " km");
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        } catch (Exception e) {
            log.warn("[{}] Relevé hebdomadaire du kilométrage Renault impossible ({}), nouvel essai la semaine suivante", vehicule.getNom(), e.toString());
            synchro.echec(SourceSynchro.KILOMETRAGE, vehicule.getId(), "Relevé impossible : " + e.getMessage());
            return false;
        }
    }

    /**
     * Récupération forcée depuis l'écran : le relevé du 1er s'il manque (premiers jours du mois), sinon le relevé du jour.
     *
     * @return true si un relevé a été enregistré
     */
    public boolean actualiserKilometrage(Vehicule vehicule) {
        return releverKilometrage(vehicule) || releverKilometrageHebdo(vehicule);
    }

    /** Pourcentage Renault (0 à 100) → fraction (0 à 1) ; null si absent ou hors bornes. */
    private static Double fraction(Double pourcent) {
        return pourcent == null || pourcent < 0 || pourcent > 100 ? null : pourcent / 100.0;
    }

    /** @return nombre de recharges ajoutées */
    public int importerRecharges(Vehicule vehicule) {
        if (!props.estActif() || !possedeUnVin(vehicule)) {
            return 0;
        }
        try {
            Long vehiculeId = vehicule.getId();
            List<ChargeRenault> recues = client.recharges(vehicule.getVin(), props.joursOuDefaut()).stream()
                    .sorted(Comparator.comparing(ChargeRenault::start))
                    .toList();
            ZoneId zone = horloge.getZone();
            log.info("[{}] Recharges Renault : {} reçue(s) sur {} jours", vehicule.getNom(), recues.size(), props.joursOuDefaut());
            int ajoutees = 0;
            for (ChargeRenault c : recues) {
                if (c.start() == null || c.end() == null || c.kwh() == null || c.kwh() <= 0
                        || c.end().isBefore(c.start())) {
                    log.info("[{}] Recharge Renault ignorée (données incomplètes ou incohérentes) : {}", vehicule.getNom(), c);
                    continue;
                }
                LocalDateTime debut = LocalDateTime.ofInstant(c.start(), zone).withNano(0);
                LocalDateTime fin = LocalDateTime.ofInstant(c.end(), zone).withNano(0);
                if (rechargeRepository.existsByVehiculeIdAndDebutLessThanEqualAndFinGreaterThanEqual(vehiculeId, fin, debut)) {
                    log.info("[{}] Recharge Renault ignorée (chevauche une recharge existante) : {} → {}, {} kWh", vehicule.getNom(), debut, fin, c.kwh());
                    continue;
                }
                Recharge r = new Recharge();
                r.setVehiculeId(vehiculeId);
                r.setLieu(Lieu.MAISON);
                r.setDebut(debut);
                r.setFin(fin);
                r.setKwh(Math.round(c.kwh() * 100) / 100.0);
                r.setPctDebut(fraction(c.niveauDebut()));
                r.setPctFin(fraction(c.niveauFin()));
                r.setCommentaire("Import automatique MyRenault");
                rechargeRepository.save(r);
                ajoutees++;
                log.info("[{}] Recharge importée : {} → {}, {} kWh (Renault)", vehicule.getNom(), debut, fin, r.getKwh());
            }
            log.info("[{}] Recharges Renault : {} ajoutée(s) sur {} reçue(s)", vehicule.getNom(), ajoutees, recues.size());
            synchro.succes(SourceSynchro.RECHARGES, vehicule.getId(), ajoutees == 0 ? "Aucune nouvelle recharge"
                    : ajoutees + (ajoutees == 1 ? " recharge ajoutée" : " recharges ajoutées"));
            return ajoutees;
        } catch (Exception e) {
            log.warn("[{}] Import des recharges Renault impossible ({}), nouvel essai au prochain passage", vehicule.getNom(), e.toString());
            synchro.echec(SourceSynchro.RECHARGES, vehicule.getId(), "Import impossible : " + e.getMessage());
            return 0;
        }
    }
}
