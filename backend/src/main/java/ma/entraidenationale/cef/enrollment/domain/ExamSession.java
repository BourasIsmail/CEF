package ma.entraidenationale.cef.enrollment.domain;

import java.math.BigDecimal;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.entraidenationale.cef.common.AuditedEntity;

/**
 * Session d'examen d'une inscription. Les trois moyennes sont saisies ; le résultat (seuil) et la mention
 * sont déterminés par le serveur ({@code ExamCalculator}). {@code finalExamStatus} = ABSENT si absent, sinon
 * TAKEN (note finale saisie) ou NOT_TAKEN.
 */
@Entity
@Table(name = "exam_session")
@Getter
@Setter
@NoArgsConstructor
public class ExamSession extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id", nullable = false, updatable = false)
    private Enrollment enrollment;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "session_type", nullable = false, length = 10, updatable = false)
    private SessionType sessionType;

    /** رقم الامتحان. */
    @Column(name = "exam_number", length = 30)
    private String examNumber;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "final_exam_status", nullable = false, length = 10)
    private ExamStatus finalExamStatus = ExamStatus.NOT_TAKEN;

    @Column(name = "final_exam_grade", precision = 5, scale = 2)
    private BigDecimal finalExamGrade;

    @Column(name = "modules_average", precision = 5, scale = 2)
    private BigDecimal modulesAverage;

    @Column(name = "overall_average", precision = 5, scale = 2)
    private BigDecimal overallAverage;

    @Column(name = "pass_threshold", nullable = false, precision = 4, scale = 2)
    private BigDecimal passThreshold = new BigDecimal("10.00");

    @Column
    private Boolean passed;

    @Column(length = 30)
    private String mention;
}
