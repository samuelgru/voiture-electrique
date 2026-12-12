package fr.perso.zoe.service;

import fr.perso.zoe.model.Parametres;
import fr.perso.zoe.repository.ParametresRepository;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ParametresService {

    private final ParametresRepository repository;

    public ParametresService(ParametresRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Parametres get() {
        return repository.findById(Parametres.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Paramètres absents de la base"));
    }

    @Transactional
    public Parametres enregistrer(Parametres p) {
        valider(p);
        p.setId(Parametres.SINGLETON_ID);
        return repository.save(p);
    }

    /**
     * Le contrat est facultatif, mais jamais à moitié : le kilométrage et la durée vont ensemble, et la pénalité
     * n'a de sens qu'avec un forfait kilométrique.
     */
    private static void valider(Parametres p) {
        if (p.getContratDebut() == null) {
            throw refus("La date de début est obligatoire");
        }
        if (p.getKmDebut() < 0) {
            throw refus("Le compteur au début ne peut pas être négatif");
        }
        boolean km = p.getContratKm() != null;
        boolean duree = p.getContratDureeAns() != null;
        if (km != duree) {
            throw refus("Renseigne à la fois le kilométrage et la durée du contrat, ou ni l'un ni l'autre");
        }
        if (km && p.getContratKm() <= 0) {
            throw refus("Le kilométrage du contrat doit être supérieur à 0");
        }
        if (duree && p.getContratDureeAns() < 1) {
            throw refus("La durée du contrat doit être d'au moins 1 an");
        }
        if (p.getPenaliteParKm() != null) {
            if (!p.isContratDefini()) {
                throw refus("La pénalité par km n'a de sens qu'avec un kilométrage et une durée de contrat");
            }
            if (p.getPenaliteParKm() < 0) {
                throw refus("La pénalité par km ne peut pas être négative");
            }
        }
    }

    private static ResponseStatusException refus(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
