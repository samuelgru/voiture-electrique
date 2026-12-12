package fr.perso.zoe.service;

import fr.perso.zoe.dto.ConsolidationDto;
import fr.perso.zoe.dto.MoisDto;
import fr.perso.zoe.dto.SyntheseDto;
import fr.perso.zoe.model.Vehicule;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Additionne les synthèses de tous les véhicules (voir {@link ConsolidationDto}). */
@Service
public class ConsolidationService {

    private final VehiculeService vehiculeService;
    private final SyntheseService syntheseService;
    private final ZoneId zone;

    public ConsolidationService(VehiculeService vehiculeService, SyntheseService syntheseService,
                                @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this.vehiculeService = vehiculeService;
        this.syntheseService = syntheseService;
        this.zone = ZoneId.of(zone);
    }

    @Transactional(readOnly = true)
    public ConsolidationDto calculer() {
        return calculer(LocalDate.now(zone));
    }

    @Transactional(readOnly = true)
    public ConsolidationDto calculer(LocalDate aujourdhui) {
        List<Vehicule> vehicules = vehiculeService.lister();
        List<SyntheseDto> syntheses = vehicules.stream().map(v -> syntheseService.calculer(v.getId(), aujourdhui)).toList();

        List<ConsolidationDto.Ligne> lignes = new ArrayList<>();
        int km = 0;
        double kwh = 0, cout = 0, essence = 0, gain = 0;
        // Pour le coût aux 100 km : seuls les véhicules qui ont des kilomètres, sinon leur coût fausserait le ratio
        int kmAvecKm = 0;
        double coutAvecKm = 0;
        for (int i = 0; i < vehicules.size(); i++) {
            Vehicule v = vehicules.get(i);
            SyntheseDto s = syntheses.get(i);
            lignes.add(new ConsolidationDto.Ligne(v.getId(), v.getNom(), s.contratDebut(), s.kmParcourus(), s.kwhTotal(),
                    s.coutElectricite(), s.coutAu100km(), s.coutEssence(), s.gainTotal(), s.contratDefini(),
                    s.contratTermine(), s.ecartContratMoisPrecedent(), s.penalite()));
            kwh += s.kwhTotal();
            cout += s.coutElectricite();
            essence += s.coutEssence();
            gain += s.gainTotal();
            if (s.kmParcourus() != null) {
                km += s.kmParcourus();
                if (s.kmParcourus() > 0) {
                    kmAvecKm += s.kmParcourus();
                    coutAvecKm += s.coutElectricite();
                }
            }
        }
        Double coutAu100 = kmAvecKm > 0 ? coutAvecKm / kmAvecKm * 100 : null;
        ConsolidationDto.Total total = new ConsolidationDto.Total(km, kwh, cout, coutAu100, essence, gain);

        // Axe des mois : du plus ancien début de suivi au mois courant
        LocalDate premier = syntheses.stream().map(s -> s.contratDebut().withDayOfMonth(1)).min(LocalDate::compareTo).orElse(null);
        List<LocalDate> mois = new ArrayList<>();
        if (premier != null) {
            LocalDate courant = aujourdhui.withDayOfMonth(1);
            for (LocalDate m = premier; !m.isAfter(courant); m = m.plusMonths(1)) {
                mois.add(m);
            }
        }
        List<ConsolidationDto.Serie> series = new ArrayList<>();
        for (int i = 0; i < vehicules.size(); i++) {
            SyntheseDto s = syntheses.get(i);
            List<Double> couts = new ArrayList<>();
            for (LocalDate m : mois) {
                couts.add(s.mois().stream().filter(x -> x.mois().equals(m)).mapToDouble(MoisDto::cout).findFirst().orElse(0));
            }
            series.add(new ConsolidationDto.Serie(vehicules.get(i).getId(), vehicules.get(i).getNom(), couts));
        }
        return new ConsolidationDto(lignes, total, mois, series);
    }
}
