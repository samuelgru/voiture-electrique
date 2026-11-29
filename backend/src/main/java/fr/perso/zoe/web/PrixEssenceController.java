package fr.perso.zoe.web;

import fr.perso.zoe.model.PrixEssence;
import fr.perso.zoe.model.SourcePrix;
import fr.perso.zoe.repository.PrixEssenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Prix de l'essence (réservé à l'admin, comme les tarifs). */
@RestController
@RequestMapping("/api/prix-essence")
public class PrixEssenceController {

    private final PrixEssenceRepository repository;

    public PrixEssenceController(PrixEssenceRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<PrixEssence> lister() {
        return repository.findAllByOrderByDateEffetAsc();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PrixEssence creer(@RequestBody PrixEssence prix) {
        prix.setId(null);
        return enregistrer(prix);
    }

    @PutMapping("/{id}")
    public PrixEssence modifier(@PathVariable Long id, @RequestBody PrixEssence prix) {
        if (!repository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Prix introuvable");
        }
        prix.setId(id);
        return enregistrer(prix);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        repository.deleteById(id);
    }

    private PrixEssence enregistrer(PrixEssence prix) {
        if (prix.getDateEffet() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date d'effet obligatoire");
        }
        if (!(prix.getPrixLitre() >= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le prix du litre doit être positif");
        }
        // Une modification manuelle (y compris d'un prix relevé automatiquement) devient un prix manuel
        prix.setSource(SourcePrix.MANUEL);
        try {
            return repository.saveAndFlush(prix);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un prix existe déjà à cette date d'effet");
        }
    }
}
