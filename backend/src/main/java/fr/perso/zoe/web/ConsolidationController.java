package fr.perso.zoe.web;

import fr.perso.zoe.dto.ConsolidationDto;
import fr.perso.zoe.service.ConsolidationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vue d'ensemble de tous les véhicules, en lecture pour tous les rôles. */
@RestController
@RequestMapping("/api/consolidation")
public class ConsolidationController {

    private final ConsolidationService service;

    public ConsolidationController(ConsolidationService service) {
        this.service = service;
    }

    @GetMapping
    public ConsolidationDto consolidation() {
        return service.calculer();
    }
}
