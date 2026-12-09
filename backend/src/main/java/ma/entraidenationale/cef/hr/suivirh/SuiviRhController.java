package ma.entraidenationale.cef.hr.suivirh;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.ImportRequest;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.ImportResult;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.Person;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.Province;

/** Personnel de l'Entraide Nationale (SUIVI RH) : réservé à ceux qui créent du personnel (ADMIN, PROVINCIAL). */
@RestController
@RequestMapping("/api/suivi-rh")
@PreAuthorize("hasAnyRole('ADMIN','PROVINCIAL')")
@RequiredArgsConstructor
@Tag(name = "SUIVI RH")
class SuiviRhController {

    private final SuiviRhService service;
    private final SuiviRhClient client;

    /** Indique si l'accès est configuré (le formulaire garde la saisie manuelle sinon). */
    @GetMapping("/status")
    java.util.Map<String, Boolean> status() {
        return java.util.Map.of("configured", client.configured());
    }

    @GetMapping("/provinces")
    List<Province> provinces() {
        return service.provinces();
    }

    @GetMapping("/persons")
    List<Person> persons(@RequestParam long provinceId) {
        return service.persons(provinceId);
    }

    @PostMapping("/import")
    ImportResult importPersons(@Valid @RequestBody ImportRequest request) {
        return service.importPersons(request);
    }
}
