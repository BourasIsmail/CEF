package ma.entraidenationale.cef.enrollment.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ma.entraidenationale.cef.audit.AuditService;
import ma.entraidenationale.cef.common.BusinessRuleException;
import ma.entraidenationale.cef.common.ConflictException;
import ma.entraidenationale.cef.enrollment.api.EnrollmentDtos.Bulletin;
import ma.entraidenationale.cef.enrollment.api.EnrollmentDtos.DiplomaView;
import ma.entraidenationale.cef.enrollment.api.EnrollmentDtos.SessionRequest;
import ma.entraidenationale.cef.enrollment.api.EnrollmentDtos.SessionView;
import ma.entraidenationale.cef.enrollment.domain.Enrollment;
import ma.entraidenationale.cef.enrollment.domain.EnrollmentRepository;
import ma.entraidenationale.cef.enrollment.domain.EnrollmentStatus;
import ma.entraidenationale.cef.enrollment.domain.ExamResult;
import ma.entraidenationale.cef.enrollment.domain.ExamSession;
import ma.entraidenationale.cef.enrollment.domain.ExamSessionRepository;
import ma.entraidenationale.cef.enrollment.domain.ExamStatus;
import ma.entraidenationale.cef.enrollment.domain.SessionType;
import ma.entraidenationale.cef.enrollment.service.ExamCalculator.Outcome;

/**
 * Examens et bulletin (بيان النقط). Le client saisit les trois moyennes ; le serveur déduit issue (seuil), mention
 * et le statut de l'inscription (le rattrapage reprend TOUS les examens et fait foi s'il existe).
 */
@Service
@RequiredArgsConstructor
public class ExamService {

    private static final String AUDIT_TYPE = "EXAM_SESSION";
    private static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("10.00");

    private final EnrollmentService enrollmentService;
    private final EnrollmentRepository enrollments;
    private final ExamSessionRepository examSessions;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Bulletin bulletin(Long enrollmentId) {
        return toBulletin(enrollmentService.requireVisible(enrollmentId));
    }

    /** Crée ou remplace la saisie d'une session. */
    @Transactional
    public Bulletin saveSession(Long enrollmentId, SessionType type, SessionRequest req) {
        Enrollment e = enrollmentService.requireManaged(enrollmentId);
        if (e.getStatus() == EnrollmentStatus.DEPARTED) {
            throw rule("exam.enrollment_departed", "Aucune session pour un bénéficiaire parti");
        }
        if (type == SessionType.MAKEUP) {
            ExamSession normal = e.session(SessionType.NORMAL);
            if (normal == null || !makeupAllowedAfter(ExamSessionResult.of(normal))) {
                throw rule("exam.makeup_not_allowed", "Le rattrapage n'est possible qu'après une session normale échouée ou absente");
            }
        }

        ExamSession s = e.session(type);
        Map<String, Object> before = null;
        boolean isNew = s == null;
        if (isNew) {
            s = new ExamSession();
            s.setEnrollment(e);
            s.setSessionType(type);
        } else {
            before = snapshot(s);
        }

        // --- application de la saisie (moyennes saisies, sans calcul)
        boolean absent = req.absent();
        BigDecimal threshold = req.passThreshold() == null ? DEFAULT_THRESHOLD : req.passThreshold();
        s.setExamNumber(blankToNull(req.examNumber()));
        s.setPassThreshold(threshold);
        s.setModulesAverage(absent ? null : scale(req.modulesAverage()));
        s.setFinalExamGrade(absent ? null : scale(req.finalExamGrade()));
        s.setOverallAverage(absent ? null : scale(req.overallAverage()));
        s.setFinalExamStatus(absent ? ExamStatus.ABSENT : req.finalExamGrade() != null ? ExamStatus.TAKEN : ExamStatus.NOT_TAKEN);
        Outcome outcome = ExamCalculator.compute(absent, s.getModulesAverage(), s.getFinalExamGrade(), s.getOverallAverage(), threshold);
        s.setPassed(outcome.passed());
        s.setMention(outcome.mention());

        if (isNew) {
            // persist explicite : un « save » sur l'inscription (déjà gérée) fusionnerait une copie et laisserait ce
            // objet sans identifiant
            s = examSessions.saveAndFlush(s);
            e.getSessions().add(s);
        }
        return persist(e, s, isNew, before);
    }

    @Transactional
    public Bulletin deleteSession(Long enrollmentId, SessionType type) {
        Enrollment e = enrollmentService.requireManaged(enrollmentId);
        ExamSession s = e.session(type);
        if (s == null) {
            throw new ma.entraidenationale.cef.common.NotFoundException("Aucune session " + type + " pour cette inscription");
        }
        if (type == SessionType.NORMAL && e.session(SessionType.MAKEUP) != null) {
            throw rule("exam.makeup_exists", "Supprimez d'abord la session de rattrapage");
        }
        audit.deleted(AUDIT_TYPE, s.getId(), EnrollmentService.ROOT_TYPE, e.getBeneficiary().getId(), snapshot(s));
        e.getSessions().remove(s);
        updateStatus(e);
        enrollments.saveAndFlush(e);
        return toBulletin(e);
    }

    private Bulletin persist(Enrollment e, ExamSession s, boolean isNew, Map<String, Object> before) {
        updateStatus(e);
        enrollments.saveAndFlush(e);
        Long root = e.getBeneficiary().getId();
        if (isNew) {
            audit.created(AUDIT_TYPE, s.getId(), EnrollmentService.ROOT_TYPE, root, snapshot(s));
        } else {
            audit.updated(AUDIT_TYPE, s.getId(), EnrollmentService.ROOT_TYPE, root, before, snapshot(s));
        }
        return toBulletin(e);
    }

    /** Recalcule le statut d'après les sessions ; refuse de quitter « diplômé » tant qu'un diplôme existe. */
    private void updateStatus(Enrollment e) {
        EnrollmentStatus target = EnrollmentService.deriveStatus(e);
        if (target == e.getStatus()) {
            return;
        }
        if (e.getStatus() == EnrollmentStatus.GRADUATED && e.getDiploma() != null) {
            throw new ConflictException("exam.diploma_issued", "Un diplôme a été émis : supprimez-le avant de modifier le résultat");
        }
        Map<String, Object> before = EnrollmentService.snapshot(e);
        e.setStatus(target);
        audit.updated(EnrollmentService.AUDIT_TYPE, e.getId(), EnrollmentService.ROOT_TYPE, e.getBeneficiary().getId(),
                before, EnrollmentService.snapshot(e));
    }

    // ------------------------------------------------------------------ projection

    private static boolean makeupAllowedAfter(ExamResult normalResult) {
        return normalResult == ExamResult.FAILED || normalResult == ExamResult.ABSENT;
    }

    private Bulletin toBulletin(Enrollment e) {
        List<SessionView> sessions = new ArrayList<>();
        e.getSessions().stream().sorted(Comparator.comparing(ExamSession::getSessionType)).forEach(s ->
                sessions.add(new SessionView(s.getSessionType(), s.getExamNumber(), s.getFinalExamStatus() == ExamStatus.ABSENT,
                        s.getModulesAverage(), s.getFinalExamGrade(), s.getOverallAverage(), s.getPassThreshold(),
                        ExamSessionResult.of(s), s.getPassed(), s.getMention(), s.getUpdatedAt(), s.getUpdatedBy())));

        ExamSession normal = e.session(SessionType.NORMAL);
        boolean makeupAllowed = e.getStatus() != EnrollmentStatus.DEPARTED && e.getDiploma() == null
                && normal != null && makeupAllowedAfter(ExamSessionResult.of(normal));
        var d = e.getDiploma();
        DiplomaView diploma = d == null ? null : new DiplomaView(d.getId(), d.getSerialNumber(), d.getReceivedDate(), d.getAdditionalInfo());
        var b = e.getBeneficiary();
        return new Bulletin(e.getId(), b.getId(), b.getFullNameAr(), b.getFullNameFr(), b.getRegistrationNumber(),
                e.getSeason().getLabel(), e.getCenter().getNameAr(), e.getCenter().getNameFr(),
                e.getFiliere().getNameAr(), e.getFiliere().getNameFr(),
                e.getStatus(), e.getExamDate(), sessions, makeupAllowed, diploma);
    }

    private static Map<String, Object> snapshot(ExamSession s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessionType", s.getSessionType().name());
        m.put("examNumber", s.getExamNumber());
        m.put("absent", s.getFinalExamStatus() == ExamStatus.ABSENT);
        m.put("modulesAverage", s.getModulesAverage() == null ? null : s.getModulesAverage().toPlainString());
        m.put("finalExamGrade", s.getFinalExamGrade() == null ? null : s.getFinalExamGrade().toPlainString());
        m.put("overallAverage", s.getOverallAverage() == null ? null : s.getOverallAverage().toPlainString());
        m.put("passThreshold", s.getPassThreshold().toPlainString());
        m.put("passed", s.getPassed());
        m.put("mention", s.getMention());
        return m;
    }

    private static BusinessRuleException rule(String code, String message) {
        return new BusinessRuleException(code, message);
    }

    private static BigDecimal scale(BigDecimal v) {
        return v == null ? null : v.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
