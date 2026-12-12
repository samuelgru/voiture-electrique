package fr.perso.zoe.web;

import fr.perso.zoe.dto.SyntheseDto;
import fr.perso.zoe.service.SyntheseService;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/synthese")
public class SyntheseController {

    private final SyntheseService service;
    private final VehiculeService vehicules;

    public SyntheseController(SyntheseService service, VehiculeService vehicules) {
        this.service = service;
        this.vehicules = vehicules;
    }

    /** Sans {@code vehiculeId}, le véhicule par défaut. */
    @GetMapping
    public SyntheseDto synthese(@RequestParam(required = false) Long vehiculeId) {
        return service.calculer(vehicules.resoudre(vehiculeId));
    }
}
