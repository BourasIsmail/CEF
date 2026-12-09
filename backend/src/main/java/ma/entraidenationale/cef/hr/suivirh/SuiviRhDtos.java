package ma.entraidenationale.cef.hr.suivirh;

import java.util.List;

import ma.entraidenationale.cef.beneficiary.domain.Gender;

/** Contrats d'API pour le personnel de l'Entraide Nationale issu de SUIVI RH. */
public final class SuiviRhDtos {

    private SuiviRhDtos() {
    }

    public record Province(long id, String symbols, String nameAr, String nameFr, String coordinationNameAr, String coordinationNameFr) {
    }

    /** {@code alreadyImported} : un agent porte déjà ce matricule comme numéro d'ordre. */
    public record Person(long ppr, String matricule, String nameAr, String nameFr, String gradeAr, String gradeFr,
                         Integer echelle, boolean alreadyImported) {
    }

    public record ImportPerson(long ppr, @jakarta.validation.constraints.NotNull Gender gender) {
    }

    /** Création d'agents EN à partir de SUIVI RH, dans un centre, pour une province SUIVI RH donnée. */
    public record ImportRequest(
            @jakarta.validation.constraints.NotNull Long centerId,
            @jakarta.validation.constraints.NotNull ma.entraidenationale.cef.hr.domain.EmployeeType employeeType,
            @jakarta.validation.constraints.NotNull Long suiviRhProvinceId,
            @jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid List<ImportPerson> persons) {
    }

    public record ImportResult(int created, List<String> skipped) {
    }
}
