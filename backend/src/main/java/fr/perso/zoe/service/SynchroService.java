package fr.perso.zoe.service;

import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.model.Synchro;
import fr.perso.zoe.repository.SynchroRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

/** Mémorise la date et le résultat de la dernière récupération de chaque source (planifiée ou forcée). */
@Service
public class SynchroService {

    private static final Logger log = LoggerFactory.getLogger(SynchroService.class);

    private final SynchroRepository repository;

    public SynchroService(SynchroRepository repository) {
        this.repository = repository;
    }

    public void succes(SourceSynchro source, String message) {
        enregistrer(source, true, message);
    }

    public void echec(SourceSynchro source, String message) {
        enregistrer(source, false, message);
    }

    public Optional<Synchro> derniere(SourceSynchro source) {
        return repository.findById(source);
    }

    private void enregistrer(SourceSynchro source, boolean succes, String message) {
        try {
            String m = message != null && message.length() > 300 ? message.substring(0, 300) : message;
            repository.save(new Synchro(source, Instant.now(), succes, m));
        } catch (Exception e) {
            // Le suivi ne doit jamais faire échouer une récupération
            log.warn("Mémorisation de la récupération {} impossible ({})", source, e.toString());
        }
    }
}
