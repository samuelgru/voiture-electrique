package fr.perso.zoe.web;

import fr.perso.zoe.model.Vehicule;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Consultation ouverte à tous les rôles ; création et modification réservées à l'administrateur (voir SecuriteConfig). */
@RestController
@RequestMapping("/api/vehicules")
public class VehiculeController {

    private final VehiculeService service;

    public VehiculeController(VehiculeService service) {
        this.service = service;
    }

    @GetMapping
    public List<Vehicule> lister(Authentication auth) {
        return service.lister().stream().map(v -> pourLecteur(v, auth)).toList();
    }

    @GetMapping("/{id}")
    public Vehicule get(@PathVariable Long id, Authentication auth) {
        return pourLecteur(service.get(id), auth);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Vehicule creer(@RequestBody Vehicule vehicule) {
        return service.creer(vehicule);
    }

    @PutMapping("/{id}")
    public Vehicule modifier(@PathVariable Long id, @RequestBody Vehicule vehicule) {
        return service.modifier(id, vehicule);
    }

    /** Le VIN est un identifiant du véhicule : réservé à l'administrateur (les autres rôles reçoivent une copie sans VIN). */
    private static Vehicule pourLecteur(Vehicule v, Authentication auth) {
        boolean admin = auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (admin) return v;
        Vehicule c = new Vehicule();
        c.setId(v.getId());
        c.setNom(v.getNom());
        c.setContratDebut(v.getContratDebut());
        c.setContratDureeAns(v.getContratDureeAns());
        c.setContratKm(v.getContratKm());
        c.setKmDebut(v.getKmDebut());
        c.setPenaliteParKm(v.getPenaliteParKm());
        c.setConsoEssenceL100(v.getConsoEssenceL100());
        return c;
    }
}
