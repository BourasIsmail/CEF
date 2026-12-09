package ma.entraidenationale.cef.hr.suivirh;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ma.entraidenationale.cef.hr.domain.AdministrativeStatus;
import ma.entraidenationale.cef.hr.domain.EmployeeRepository;
import ma.entraidenationale.cef.hr.api.EmployeeDtos;
import ma.entraidenationale.cef.hr.service.EmployeeService;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhClient.RemotePerson;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.ImportRequest;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.ImportResult;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.Person;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhDtos.Province;

/** Liste le personnel de l'Entraide Nationale connu de SUIVI RH et le rattache à un centre (un agent créé par personne). */
@Service
@RequiredArgsConstructor
public class SuiviRhService {

    private final SuiviRhClient client;
    private final EmployeeRepository employees;
    private final EmployeeService employeeService;

    public List<Province> provinces() {
        return client.provinces();
    }

    @Transactional(readOnly = true)
    public List<Person> persons(long provinceId) {
        return client.persons(provinceId).stream()
                .map(p -> new Person(p.ppr(), p.matricule(), p.nameAr(), p.nameFr(), p.gradeAr(), p.gradeFr(), p.echelle(),
                        p.matricule() != null && employees.existsByRankNumber(p.matricule())))
                .toList();
    }

    /** Les données viennent de SUIVI RH (jamais du navigateur) ; le matricule devient le numéro d'ordre. */
    @Transactional
    public ImportResult importPersons(ImportRequest req) {
        Map<Long, RemotePerson> remote = client.persons(req.suiviRhProvinceId()).stream()
                .collect(Collectors.toMap(RemotePerson::ppr, Function.identity(), (a, b) -> a));
        int created = 0;
        List<String> skipped = new ArrayList<>();
        for (SuiviRhDtos.ImportPerson ip : req.persons()) {
            RemotePerson p = remote.get(ip.ppr());
            if (p == null || p.matricule() == null || p.matricule().isBlank()) {
                skipped.add(String.valueOf(ip.ppr()));
                continue;
            }
            if (employees.existsByRankNumber(p.matricule())) {
                skipped.add(p.matricule());
                continue;
            }
            String nameAr = p.nameAr() != null && !p.nameAr().isBlank() ? p.nameAr() : p.nameFr();
            String grade = p.gradeAr() != null && !p.gradeAr().isBlank() ? p.gradeAr() : p.gradeFr();
            employeeService.create(new EmployeeDtos.Request(null, req.centerId(), req.employeeType(),
                    AdministrativeStatus.ENTRAIDE_NATIONALE, null, null, nameAr, p.nameFr(), ip.gender(),
                    null, null, null, null, null, null, null, null, null, null, null, null, null,
                    grade, p.echelle() == null ? null : String.valueOf(p.echelle()), p.matricule(), null, null, null));
            created++;
        }
        return new ImportResult(created, skipped);
    }
}
