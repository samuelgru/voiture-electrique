package fr.perso.zoe.web;

import fr.perso.zoe.model.ReleveKm;
import fr.perso.zoe.repository.ReleveKmRepository;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/releves")
public class ReleveKmController {

    private final ReleveKmRepository repository;
    private final VehiculeService vehicules;

    public ReleveKmController(ReleveKmRepository repository, VehiculeService vehicules) {
        this.repository = repository;
        this.vehicules = vehicules;
    }

    /** Sans {@code vehiculeId}, le véhicule par défaut. */
    @GetMapping
    public List<ReleveKm> lister(@RequestParam(required = false) Long vehiculeId) {
        return repository.findAllByVehiculeIdOrderByDateReleveAsc(vehicules.resoudre(vehiculeId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReleveKm creer(@RequestParam(required = false) Long vehiculeId, @RequestBody ReleveKm releve) {
        releve.setId(null);
        releve.setVehiculeId(vehicules.resoudre(vehiculeId));
        return enregistrer(releve);
    }

    /** Un relevé reste toujours rattaché à son véhicule d'origine. */
    @PutMapping("/{id}")
    public ReleveKm modifier(@PathVariable Long id, @RequestBody ReleveKm releve) {
        ReleveKm existant = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Relevé introuvable"));
        releve.setId(id);
        releve.setVehiculeId(existant.getVehiculeId());
        return enregistrer(releve);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        repository.deleteById(id);
    }

    private ReleveKm enregistrer(ReleveKm releve) {
        if (releve.getDateReleve() == null || releve.getKilometrage() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date et kilométrage obligatoires");
        }
        return repository.save(releve);
    }
}
