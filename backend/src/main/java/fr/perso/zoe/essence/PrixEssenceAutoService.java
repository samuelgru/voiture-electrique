package fr.perso.zoe.essence;

import fr.perso.zoe.model.PrixEssence;
import fr.perso.zoe.model.SourcePrix;
import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.repository.PrixEssenceRepository;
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
import java.time.ZoneId;

/**
 * Alimente la table prix_essence : un prix (SP95-E10, moyenne du département) par mois, daté du 1er du mois.
 * <p>
 * Le relevé est tenté chaque jour mais n'écrit qu'une fois par mois : dès qu'un prix existe pour le mois
 * (relevé automatique ou saisie manuelle), les passages suivants ne font rien. Cela rattrape une API
 * indisponible le 1er, ou un serveur éteint, sans interroger l'API plus d'une fois par jour.
 */
@Service
public class PrixEssenceAutoService {

    private static final Logger log = LoggerFactory.getLogger(PrixEssenceAutoService.class);

    private final PrixEssenceRepository repository;
    private final PrixCarburantClient client;
    private final EssenceProperties props;
    private final SynchroService synchro;
    private final Clock horloge;

    @Autowired
    public PrixEssenceAutoService(PrixEssenceRepository repository, PrixCarburantClient client,
                                  EssenceProperties props, SynchroService synchro,
                                  @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this(repository, client, props, synchro, Clock.system(ZoneId.of(zone)));
    }

    PrixEssenceAutoService(PrixEssenceRepository repository, PrixCarburantClient client, EssenceProperties props,
                           SynchroService synchro, Clock horloge) {
        this.repository = repository;
        this.client = client;
        this.props = props;
        this.synchro = synchro;
        this.horloge = horloge;
    }

    /** Au démarrage : rattrape le mois courant si le serveur était éteint lors du dernier passage. */
    @EventListener(ApplicationReadyEvent.class)
    public void auDemarrage() {
        releverMoisCourant();
    }

    @Scheduled(cron = "${zoe.essence.cron:0 30 6 * * *}", zone = "${zoe.timezone:Europe/Paris}")
    public void planifie() {
        releverMoisCourant();
    }

    /** @return true si un nouveau prix a été enregistré */
    public boolean releverMoisCourant() {
        if (!props.estActif()) {
            return false;
        }
        LocalDate debutMois = LocalDate.now(horloge).withDayOfMonth(1);
        try {
            if (repository.existsByDateEffet(debutMois)) {
                synchro.succes(SourceSynchro.ESSENCE, "Prix du mois déjà enregistré");
                return false;
            }
            return client.prixMoyenE10().map(prix -> {
                repository.save(new PrixEssence(debutMois, prix, SourcePrix.AUTO));
                log.info("Prix du SP95-E10 relevé pour le {} : {} €/L (département {})",
                        debutMois, prix, props.departement());
                synchro.succes(SourceSynchro.ESSENCE, "Nouveau prix relevé : " + prix + " €/L");
                return true;
            }).orElseGet(() -> {
                synchro.echec(SourceSynchro.ESSENCE, "Prix de l'essence indisponible");
                return false;
            });
        } catch (DataIntegrityViolationException e) {
            // Prix saisi à la main entre-temps : on ne l'écrase jamais
            synchro.succes(SourceSynchro.ESSENCE, "Prix du mois déjà enregistré");
            return false;
        } catch (Exception e) {
            // Ne jamais faire tomber le scheduler ni le démarrage : nouvel essai au prochain passage
            log.warn("Relevé du prix de l'essence impossible ({}), nouvel essai au prochain passage", e.toString());
            synchro.echec(SourceSynchro.ESSENCE, "Relevé impossible : " + e.getMessage());
            return false;
        }
    }
}
