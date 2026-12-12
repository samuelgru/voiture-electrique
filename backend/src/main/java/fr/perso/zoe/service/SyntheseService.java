package fr.perso.zoe.service;

import fr.perso.zoe.dto.MoisDto;
import fr.perso.zoe.dto.RechargeDto;
import fr.perso.zoe.dto.SyntheseDto;
import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.model.PrixEssence;
import fr.perso.zoe.model.ReleveKm;
import fr.perso.zoe.model.Tarif;
import fr.perso.zoe.repository.PrixEssenceRepository;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.repository.TarifRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Reproduit les calculs de l'onglet "Synthèse". */
@Service
public class SyntheseService {

    private final VehiculeService vehiculeService;
    private final RechargeService rechargeService;
    private final TarifRepository tarifRepository;
    private final PrixEssenceRepository prixEssenceRepository;
    private final ReleveKmRepository releveRepository;
    private final CalculRechargeService calcul;
    private final ZoneId zone;

    public SyntheseService(VehiculeService vehiculeService, RechargeService rechargeService,
                           TarifRepository tarifRepository, PrixEssenceRepository prixEssenceRepository,
                           ReleveKmRepository releveRepository, CalculRechargeService calcul, @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this.vehiculeService = vehiculeService;
        this.rechargeService = rechargeService;
        this.tarifRepository = tarifRepository;
        this.prixEssenceRepository = prixEssenceRepository;
        this.releveRepository = releveRepository;
        this.calcul = calcul;
        this.zone = ZoneId.of(zone);
    }

    @Transactional(readOnly = true)
    public SyntheseDto calculer(Long vehiculeId) {
        return calculer(vehiculeId, LocalDate.now(zone));
    }

    @Transactional(readOnly = true)
    public SyntheseDto calculer(Long vehiculeId, LocalDate aujourdhui) {
        Vehicule p = vehiculeService.get(vehiculeId);
        List<Tarif> tarifs = tarifRepository.findAllByOrderByDateEffetAsc();
        List<PrixEssence> prixEssences = prixEssenceRepository.findAllByOrderByDateEffetAsc();
        List<ReleveKm> releves = releveRepository.findAllByVehiculeIdOrderByDateReleveAsc(vehiculeId);
        List<RechargeDto> recharges = rechargeService.lister(vehiculeId);

        // --- Contrat : facultatif. Le suivi part toujours de la date et du kilométrage de début.
        LocalDate contratDebut = p.getContratDebut().withDayOfMonth(1);
        boolean contratDefini = p.isContratDefini();
        LocalDate contratFin = contratDefini ? contratDebut.plusYears(p.getContratDureeAns()) : null;
        boolean contratTermine = contratDefini && !aujourdhui.isBefore(contratFin);
        Double kmParAn = contratDefini ? (double) p.getContratKm() / p.getContratDureeAns() : null;
        Double kmParMois = contratDefini ? kmParAn / 12 : null;
        Double kmParJour = contratDefini ? kmParMois / 30 : null;

        // --- Relevés kilométriques
        ReleveKm dernier = releves.isEmpty() ? null : releves.get(releves.size() - 1);
        Integer kmActuel = dernier != null ? dernier.getKilometrage() : null;
        Integer kmParcourus = kmActuel != null ? kmActuel - p.getKmDebut() : null;

        // Premier relevé de chaque mois = kilométrage en début de mois
        Map<YearMonth, Integer> kmDebutMois = new HashMap<>();
        for (ReleveKm r : releves) {
            kmDebutMois.putIfAbsent(YearMonth.from(r.getDateReleve()), r.getKilometrage());
        }
        kmDebutMois.putIfAbsent(YearMonth.from(contratDebut), p.getKmDebut());

        // Recharges regroupées par mois de début
        Map<YearMonth, List<RechargeDto>> rechargesParMois = new HashMap<>();
        for (RechargeDto r : recharges) {
            rechargesParMois.computeIfAbsent(YearMonth.from(r.debut()), k -> new ArrayList<>()).add(r);
        }

        // --- Tableau mensuel : du début du suivi jusqu'au mois courant. Le suivi continue après la fin
        // du contrat (véhicule conservé) : seuls les calculs liés au forfait s'arrêtent.
        YearMonth premier = YearMonth.from(contratDebut);
        YearMonth courant = YearMonth.from(aujourdhui);
        YearMonth premierMoisHorsContrat = contratDefini ? YearMonth.from(contratFin) : null;

        List<MoisDto> mois = new ArrayList<>();
        double sommeResteAFaire = 0;
        double sommeResteAFaireMoisClos = 0;
        double coutEssenceTotal = 0;
        for (YearMonth m = premier; !m.isAfter(courant); m = m.plusMonths(1)) {
            boolean enCours = m.equals(courant);
            boolean horsContrat = contratDefini && !m.isBefore(premierMoisHorsContrat);
            Integer kmDebut = kmDebutMois.get(m);
            Integer kmFin = kmDebutMois.get(m.plusMonths(1));
            if (kmFin == null && dernier != null && !dernier.getDateReleve().isBefore(m.atDay(1))) {
                kmFin = dernier.getKilometrage();
            }
            Integer kmMensuel = (kmDebut != null && kmFin != null) ? kmFin - kmDebut : null;

            Double resteAFaire = null;
            Double kmJour = null;
            if (kmMensuel != null) {
                if (contratDefini && !horsContrat) {
                    resteAFaire = kmParMois - kmMensuel;
                    sommeResteAFaire += resteAFaire;
                    if (!enCours) {
                        sommeResteAFaireMoisClos += resteAFaire;
                    }
                }
                int jours = enCours ? aujourdhui.getDayOfMonth() : m.lengthOfMonth();
                kmJour = jours > 0 ? (double) kmMensuel / jours : null;
            }

            List<RechargeDto> rm = rechargesParMois.getOrDefault(m, List.of());
            double kwh = rm.stream().mapToDouble(RechargeDto::kwh).sum();
            double cout = rm.stream().mapToDouble(RechargeDto::coutTotal).sum();

            Double prixEssence = calcul.prixEssenceApplicable(prixEssences, m.atDay(1)).map(PrixEssence::getPrixLitre).orElse(null);
            Double coutEssence = null;
            Double gain = null;
            if (prixEssence != null && kmMensuel != null) {
                coutEssence = kmMensuel / 100.0 * p.getConsoEssenceL100() * prixEssence;
                coutEssenceTotal += coutEssence;
                gain = coutEssence - cout;
            }

            mois.add(new MoisDto(m.atDay(1), enCours, horsContrat, kmDebut, kmMensuel, resteAFaire, kmJour, kwh, cout,
                    rm.size(), prixEssence, coutEssence, gain));
        }

        // --- Écart au contrat : positif = kilomètres en trop. Calculé sur les seuls mois du contrat,
        // il est donc figé une fois le contrat terminé.
        Double ecartMoisPrecedent = contratDefini ? -sommeResteAFaireMoisClos : null;
        Double ecartMois = contratDefini ? -sommeResteAFaire : null;
        Double penalite = (contratDefini && p.getPenaliteParKm() != null)
                ? Math.max(0, ecartMoisPrecedent) * p.getPenaliteParKm() : null;

        // --- Projection à la fin du contrat au rythme actuel (uniquement tant que le contrat est en cours)
        Double kmProjetes = null;
        Double ecartProjete = null;
        if (contratDefini && !contratTermine && kmParcourus != null && dernier != null) {
            long joursEcoules = ChronoUnit.DAYS.between(contratDebut, dernier.getDateReleve());
            long joursContrat = ChronoUnit.DAYS.between(contratDebut, contratFin);
            if (joursEcoules > 0) {
                kmProjetes = (double) kmParcourus / joursEcoules * joursContrat;
                ecartProjete = kmProjetes - p.getContratKm();
            }
        }

        // --- Consommation électrique (toutes les recharges)
        double kwhTotal = recharges.stream().mapToDouble(RechargeDto::kwh).sum();
        double coutElec = recharges.stream().mapToDouble(RechargeDto::coutTotal).sum();
        Double coutAu100 = (kmParcourus != null && kmParcourus > 0) ? coutElec / kmParcourus * 100 : null;
        Double kwhAu100 = (kmParcourus != null && kmParcourus > 0) ? kwhTotal / kmParcourus * 100 : null;

        // --- Comparaison essence
        Double prixLitre = calcul.prixEssenceApplicable(prixEssences, aujourdhui).map(PrixEssence::getPrixLitre).orElse(null);
        Double prixEssence100 = prixLitre != null ? p.getConsoEssenceL100() * prixLitre : null;
        double gainTotal = coutEssenceTotal - coutElec;
        long nbMoisAvecKm = mois.stream().filter(x -> x.kmMensuel() != null).count();
        Double gainParMois = nbMoisAvecKm > 0 ? gainTotal / nbMoisAvecKm : null;

        return new SyntheseDto(
                contratDebut, contratDefini, contratTermine, contratFin, p.getContratDureeAns(), p.getContratKm(),
                kmParAn, kmParMois, kmParJour,
                p.getKmDebut(), kmActuel, dernier != null ? dernier.getDateReleve() : null, kmParcourus,
                (int) nbMoisAvecKm, ecartMoisPrecedent, ecartMois, p.getPenaliteParKm(), penalite,
                kmProjetes, ecartProjete,
                kwhTotal, coutElec, coutAu100, kwhAu100,
                p.getConsoEssenceL100(), prixLitre, prixEssence100, coutEssenceTotal, gainTotal, gainParMois,
                mois);
    }
}
