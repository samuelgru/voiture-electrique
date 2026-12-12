package fr.perso.zoe.web;

import fr.perso.zoe.dto.ImportResultDto;
import fr.perso.zoe.service.ImportExcelService;
import fr.perso.zoe.service.VehiculeService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@RestController
@RequestMapping("/api/import")
public class ImportController {

    private final ImportExcelService service;
    private final VehiculeService vehicules;

    public ImportController(ImportExcelService service, VehiculeService vehicules) {
        this.service = service;
        this.vehicules = vehicules;
    }

    @PostMapping(consumes = "multipart/form-data")
    public ImportResultDto importer(@RequestParam("fichier") MultipartFile fichier,
                                    @RequestParam(required = false) Long vehiculeId) {
        try {
            return service.importer(vehicules.resoudre(vehiculeId), fichier.getInputStream());
        } catch (IOException | org.apache.poi.UnsupportedFileFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fichier Excel (.xlsx) illisible", e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
}
