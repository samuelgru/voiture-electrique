package fr.perso.zoe.web;

import fr.perso.zoe.dto.RechargeDto;
import fr.perso.zoe.dto.RechargeRequest;
import fr.perso.zoe.service.RechargeService;
import fr.perso.zoe.service.VehiculeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recharges")
public class RechargeController {

    private final RechargeService service;
    private final VehiculeService vehicules;

    public RechargeController(RechargeService service, VehiculeService vehicules) {
        this.service = service;
        this.vehicules = vehicules;
    }

    /** Sans {@code vehiculeId}, le véhicule par défaut. */
    @GetMapping
    public List<RechargeDto> lister(@RequestParam(required = false) Long vehiculeId) {
        return service.lister(vehicules.resoudre(vehiculeId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RechargeDto creer(@RequestParam(required = false) Long vehiculeId, @Valid @RequestBody RechargeRequest req) {
        return service.creer(vehicules.resoudre(vehiculeId), req);
    }

    @PutMapping("/{id}")
    public RechargeDto modifier(@PathVariable Long id, @Valid @RequestBody RechargeRequest req) {
        return service.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
