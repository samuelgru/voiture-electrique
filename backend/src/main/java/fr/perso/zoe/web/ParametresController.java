package fr.perso.zoe.web;

import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.web.bind.annotation.*;

/**
 * Réglages du véhicule par défaut : conservé pour l'écran « Paramètres » actuel, en attendant que l'écran
 * passe par {@code /api/vehicules}. Le nom et le VIN absents du corps sont conservés.
 */
@RestController
@RequestMapping("/api/parametres")
public class ParametresController {

    private final VehiculeService service;

    public ParametresController(VehiculeService service) {
        this.service = service;
    }

    @GetMapping
    public Vehicule get() {
        return service.parDefaut();
    }

    @PutMapping
    public Vehicule enregistrer(@RequestBody Vehicule corps) {
        Vehicule existant = service.parDefaut();
        if (corps.getNom() == null) corps.setNom(existant.getNom());
        if (corps.getVin() == null) corps.setVin(existant.getVin());
        return service.modifier(existant.getId(), corps);
    }
}
