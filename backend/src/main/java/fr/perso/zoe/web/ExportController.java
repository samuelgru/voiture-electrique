package fr.perso.zoe.web;

import fr.perso.zoe.service.ExportExcelService;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/export")
public class ExportController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExportExcelService service;
    private final VehiculeService vehicules;
    private final ZoneId zone;

    public ExportController(ExportExcelService service, VehiculeService vehicules,
                            @Value("${zoe.timezone:Europe/Paris}") String zone) {
        this.service = service;
        this.vehicules = vehicules;
        this.zone = ZoneId.of(zone);
    }

    @GetMapping
    public ResponseEntity<byte[]> exporter(@RequestParam(required = false) Long vehiculeId) throws IOException {
        Long id = vehicules.resoudre(vehiculeId);
        byte[] contenu = service.exporter(id);
        String nom = nomDeFichier(vehicules.get(id).getNom()) + "-" + LocalDate.now(zone) + ".xlsx";
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nom).build().toString())
                .body(contenu);
    }

    /** « Dacia Spring » → « dacia-spring » : sans accents ni caractères gênants dans un nom de fichier. */
    static String nomDeFichier(String nomVehicule) {
        String simple = Normalizer.normalize(nomVehicule == null ? "" : nomVehicule, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return simple.isEmpty() ? "zoe" : simple;
    }
}
