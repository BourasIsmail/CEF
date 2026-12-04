package ma.entraidenationale.cef.enrollment.service;

import java.math.BigDecimal;

import ma.entraidenationale.cef.enrollment.domain.ExamResult;

/**
 * Issue d'une session d'examen (classe pure). Les moyennes sont SAISIES : le serveur ne calcule rien, il compare
 * la moyenne générale au seuil (10 par défaut) et attribue la mention.
 * <ul>
 *   <li>absent → ABSENT ; une moyenne manquante → INCOMPLETE ;</li>
 *   <li>sinon PASSED si moyenne générale ≥ seuil, FAILED sinon ; mention pour une réussite uniquement.</li>
 * </ul>
 */
public final class ExamCalculator {

    private ExamCalculator() {
    }

    public record Outcome(ExamResult result, String mention) {

        public Boolean passed() {
            return switch (result) {
                case PASSED -> Boolean.TRUE;
                case FAILED -> Boolean.FALSE;
                default -> null;
            };
        }
    }

    public static Outcome compute(boolean absent, BigDecimal modulesAverage, BigDecimal finalExamGrade,
                                  BigDecimal overallAverage, BigDecimal threshold) {
        if (absent) {
            return new Outcome(ExamResult.ABSENT, null);
        }
        if (modulesAverage == null || finalExamGrade == null || overallAverage == null) {
            return new Outcome(ExamResult.INCOMPLETE, null);
        }
        if (overallAverage.compareTo(threshold) >= 0) {
            return new Outcome(ExamResult.PASSED, MentionScale.of(overallAverage));
        }
        return new Outcome(ExamResult.FAILED, null);
    }
}
