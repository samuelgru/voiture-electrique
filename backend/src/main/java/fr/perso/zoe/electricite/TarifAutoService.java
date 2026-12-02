package fr.perso.zoe.electricite;

import fr.perso.zoe.model.SourcePrix;
import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.model.Tarif;
import fr.perso.zoe.repository.TarifRepository;
import fr.perso.zoe.service.SynchroService;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Ajoute le tarif réglementé en vigueur (HC/HP, TTC) à sa date d'effet officielle quand l'application ne le connaît pas.
 * <p>
 * Tentative quotidienne et au démarrage. Rien n'est écrit si l'application possède déjà un tarif à cette date
 * <em>ou plus récent</em> : un tarif saisi à la main n'est jamais modifié ni doublé, et on ne réintroduit jamais
 * un ancien tarif. Les heures creuses (absentes du fichier de la CRE) sont recopiées du dernier tarif existant.
 */
@Service
public class TarifAutoService {

    private static final Logger log = LoggerFactory.getLogger(TarifAutoService.class);

    private final TarifRepository repository;
    private final TarifCreClient client;
    private final ElectriciteProperties props;
    private final SynchroService synchro;
    private final Clock horloge;

    @Autowired
    public TarifAutoService(TarifRepository repository, TarifCreClient client, ElectriciteProperties props,
                            SynchroService synchro, @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this(repository, client, props, synchro, Clock.system(ZoneId.of(zone)));
    }

    TarifAutoService(TarifRepository repository, TarifCreClient client, ElectriciteProperties props,
                    SynchroService synchro, Clock horloge) {
        this.repository = repository;
        this.client = client;
        this.props = props;
        this.synchro = synchro;
        this.horloge = horloge;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void auDemarrage() {
        releverTarif();
    }

    @Scheduled(cron = "${zoe.electricite.cron:0 45 6 * * *}", zone = "${zoe.timezone:Europe/Paris}")
    public void planifie() {
        releverTarif();
    }

    /** @return true si un nouveau tarif a été enregistré */
    public boolean releverTarif() {
        if (!props.estActif()) {
            return false;
        }
        try {
            List<Tarif> existants = repository.findAllByOrderByDateEffetAsc();
            return client.tarifEnVigueur(LocalDate.now(horloge)).map(officiel -> {
                Tarif dernier = existants.isEmpty() ? null : existants.get(existants.size() - 1);
                if (dernier != null && !dernier.getDateEffet().isBefore(officiel.dateDebut())) {
                    synchro.succes(SourceSynchro.TARIFS, "Tarifs à jour");
                    return false;
                }
                Tarif t = new Tarif();
                t.setDateEffet(officiel.dateDebut());
                t.setPrixHc(officiel.prixHc());
                t.setPrixHp(officiel.prixHp());
                t.setHeureDebutHc(dernier != null ? dernier.getHeureDebutHc() : LocalTime.of(22, 0));
                t.setHeureFinHc(dernier != null ? dernier.getHeureFinHc() : LocalTime.of(6, 0));
                t.setSource(SourcePrix.AUTO);
                repository.save(t);
                log.info("Tarif réglementé relevé au {} : HC {} / HP {} €/kWh TTC (heures creuses {} → {} reprises du tarif précédent)",
                        t.getDateEffet(), t.getPrixHc(), t.getPrixHp(), t.getHeureDebutHc(), t.getHeureFinHc());
                synchro.succes(SourceSynchro.TARIFS, "Nouveau tarif relevé au " + t.getDateEffet());
                return true;
            }).orElseGet(() -> {
                synchro.echec(SourceSynchro.TARIFS, "Aucun tarif officiel trouvé");
                return false;
            });
        } catch (DataIntegrityViolationException e) {
            synchro.succes(SourceSynchro.TARIFS, "Tarifs à jour");
            return false;
        } catch (Exception e) {
            log.warn("Relevé du tarif de l'électricité impossible ({}), nouvel essai au prochain passage", e.toString());
            synchro.echec(SourceSynchro.TARIFS, "Relevé impossible : " + e.getMessage());
            return false;
        }
    }
}
