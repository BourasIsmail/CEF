package ma.entraidenationale.cef.enrollment.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.entraidenationale.cef.enrollment.domain.EnrollmentStatus;
import ma.entraidenationale.cef.enrollment.domain.ExamResult;
import ma.entraidenationale.cef.enrollment.domain.SessionType;

/** Contrats d'API : inscriptions, examens (bulletin), diplôme. */
public final class EnrollmentDtos {

    private EnrollmentDtos() {
    }

    // ------------------------------------------------------------------ requêtes

    /** Inscription du bénéficiaire (dans son propre centre). {@code seasonId} vide = saison courante. */
    public record EnrollmentRequest(
            @NotNull Long filiereId,
            Long seasonId,
            @NotNull LocalDate startDate,
            LocalDate examDate) {
    }

    /** Départ avant l'examen final : date et motif obligatoires. */
    public record DepartRequest(
            @NotNull LocalDate departureDate,
            @NotBlank @Size(max = 500) String reason) {
    }

    /**
     * Saisie d'une session (remplace la saisie précédente) : les trois moyennes sont SAISIES (0–20), sans calcul.
     * {@code absent} efface les moyennes. Résultat : réussite si la moyenne générale atteint {@code passThreshold}
     * (10 par défaut).
     */
    public record SessionRequest(
            @Size(max = 30) String examNumber,
            boolean absent,
            @DecimalMin("0") @DecimalMax("20") BigDecimal modulesAverage,
            @DecimalMin("0") @DecimalMax("20") BigDecimal finalExamGrade,
            @DecimalMin("0") @DecimalMax("20") BigDecimal overallAverage,
            @DecimalMin("0") @DecimalMax("20") BigDecimal passThreshold) {
    }

    public record DiplomaRequest(
            @NotBlank @Size(max = 40) String serialNumber,
            LocalDate receivedDate,
            @Size(max = 500) String additionalInfo) {
    }

    // ------------------------------------------------------------------ réponses

    public record SessionSummary(SessionType type, ExamResult result, BigDecimal overallAverage, String mention, Boolean passed) {
    }

    public record DiplomaView(Long id, String serialNumber, LocalDate receivedDate, String additionalInfo) {
    }

    public record EnrollmentView(
            Long id, Long beneficiaryId,
            Long seasonId, String seasonLabel, Long centerId, String centerNameAr,
            Long filiereId, String filiereCode, String filiereNameAr, String filiereNameFr,
            LocalDate startDate, LocalDate examDate,
            EnrollmentStatus status, LocalDate departureDate, String departureReason,
            List<SessionSummary> sessions, DiplomaView diploma,
            Instant createdAt, Instant updatedAt) {
    }

    public record SessionView(
            SessionType type, String examNumber, boolean absent,
            BigDecimal modulesAverage, BigDecimal finalExamGrade, BigDecimal overallAverage, BigDecimal passThreshold,
            ExamResult result, Boolean passed, String mention, Instant updatedAt, String updatedBy) {
    }

    /** بيان النقط : toutes les sessions d'une inscription. */
    public record Bulletin(
            Long enrollmentId, Long beneficiaryId, String beneficiaryNameAr, String beneficiaryNameFr,
            String registrationNumber, String seasonLabel, String centerNameAr, String centerNameFr,
            String filiereNameAr, String filiereNameFr,
            EnrollmentStatus status, LocalDate examDate,
            List<SessionView> sessions,
            /** Le rattrapage peut être saisi : session normale échouée ou absente, inscription non clôturée. */
            boolean makeupAllowed, DiplomaView diploma) {
    }
}
