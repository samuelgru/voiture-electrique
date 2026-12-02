package fr.perso.zoe.web;

import fr.perso.zoe.electricite.ElectriciteProperties;
import fr.perso.zoe.electricite.TarifAutoService;
import fr.perso.zoe.essence.EssenceProperties;
import fr.perso.zoe.essence.PrixEssenceAutoService;
import fr.perso.zoe.model.SourceSynchro;
import fr.perso.zoe.model.Synchro;
import fr.perso.zoe.renault.RenaultAutoService;
import fr.perso.zoe.renault.RenaultProperties;
import fr.perso.zoe.service.SynchroService;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** Date de la dernière récupération automatique de chaque source, et récupération forcée à la demande. */
@RestController
@RequestMapping("/api/synchro")
public class SynchroController {

    /** @param actif false si la récupération automatique est désactivée dans la configuration */
    public record StatutDto(SourceSynchro source, boolean actif, Instant derniereExecution, Boolean succes, String message) {}

    private final SynchroService synchro;
    private final TarifAutoService tarifs;
    private final PrixEssenceAutoService essence;
    private final RenaultAutoService renault;
    private final ElectriciteProperties electriciteProps;
    private final EssenceProperties essenceProps;
    private final RenaultProperties renaultProps;

    public SynchroController(SynchroService synchro, TarifAutoService tarifs, PrixEssenceAutoService essence,
                             RenaultAutoService renault, ElectriciteProperties electriciteProps,
                             EssenceProperties essenceProps, RenaultProperties renaultProps) {
        this.synchro = synchro;
        this.tarifs = tarifs;
        this.essence = essence;
        this.renault = renault;
        this.electriciteProps = electriciteProps;
        this.essenceProps = essenceProps;
        this.renaultProps = renaultProps;
    }

    @GetMapping
    public List<StatutDto> lister() {
        return Arrays.stream(SourceSynchro.values()).map(this::statut).toList();
    }

    /** Force la récupération, attend son résultat et renvoie le statut mis à jour. */
    @PostMapping("/{source}")
    public StatutDto forcer(@PathVariable SourceSynchro source) {
        if (estActif(source)) {
            switch (source) {
                case TARIFS -> tarifs.releverTarif();
                case ESSENCE -> essence.releverMoisCourant();
                case KILOMETRAGE -> renault.actualiserKilometrage();
                case RECHARGES -> renault.importerRecharges();
            }
        }
        return statut(source);
    }

    private StatutDto statut(SourceSynchro source) {
        Synchro s = synchro.derniere(source).orElse(null);
        return new StatutDto(source, estActif(source),
                s == null ? null : s.getDerniereExecution(),
                s == null ? null : s.isSucces(),
                s == null ? null : s.getMessage());
    }

    private boolean estActif(SourceSynchro source) {
        return switch (source) {
            case TARIFS -> electriciteProps.estActif();
            case ESSENCE -> essenceProps.estActif();
            case KILOMETRAGE, RECHARGES -> renaultProps.estActif();
        };
    }
}
