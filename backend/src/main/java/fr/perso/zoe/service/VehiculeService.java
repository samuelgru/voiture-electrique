package fr.perso.zoe.service;

import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.repository.VehiculeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class VehiculeService {

    private static final Pattern VIN = Pattern.compile("[A-HJ-NPR-Z0-9]{17}");

    private final VehiculeRepository repository;

    public VehiculeService(VehiculeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Vehicule> lister() {
        return repository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Vehicule get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
    }

    /** Le premier véhicule créé : celui que les écrans et les relevés automatiques utilisent tant qu'aucun n'est choisi. */
    @Transactional(readOnly = true)
    public Vehicule parDefaut() {
        return repository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun véhicule configuré"));
    }

    /** Identifiant du véhicule demandé, ou du véhicule par défaut quand aucun n'est précisé. */
    @Transactional(readOnly = true)
    public Long resoudre(Long vehiculeId) {
        return vehiculeId != null ? get(vehiculeId).getId() : parDefaut().getId();
    }

    @Transactional
    public Vehicule creer(Vehicule v) {
        v.setId(null);
        return enregistrer(v);
    }

    @Transactional
    public Vehicule modifier(Long id, Vehicule v) {
        get(id);
        v.setId(id);
        return enregistrer(v);
    }

    /** Valide puis enregistre (création si l'identifiant est vide, sinon mise à jour). */
    @Transactional
    public Vehicule enregistrer(Vehicule v) {
        valider(v);
        repository.findByVin(v.getVin() == null ? "" : v.getVin())
                .filter(autre -> !autre.getId().equals(v.getId()))
                .ifPresent(autre -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Ce VIN est déjà utilisé par le véhicule « " + autre.getNom() + " »");
                });
        return repository.save(v);
    }

    /**
     * Le contrat est facultatif, mais jamais à moitié : le kilométrage et la durée vont ensemble, et la pénalité
     * n'a de sens qu'avec un forfait kilométrique.
     */
    private static void valider(Vehicule p) {
        if (p.getNom() == null || p.getNom().isBlank()) {
            throw refus("Le nom du véhicule est obligatoire");
        }
        p.setNom(p.getNom().trim());
        if (p.getNom().length() > 100) {
            throw refus("Le nom du véhicule est trop long (100 caractères maximum)");
        }
        String vin = p.getVin() == null ? "" : p.getVin().trim().toUpperCase();
        if (vin.isEmpty()) {
            p.setVin(null);
        } else if (!VIN.matcher(vin).matches()) {
            throw refus("Le VIN doit comporter 17 caractères (lettres et chiffres, sans I, O ni Q)");
        } else {
            p.setVin(vin);
        }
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
