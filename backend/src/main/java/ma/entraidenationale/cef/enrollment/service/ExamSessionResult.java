package ma.entraidenationale.cef.enrollment.service;

import ma.entraidenationale.cef.enrollment.domain.ExamResult;
import ma.entraidenationale.cef.enrollment.domain.ExamSession;
import ma.entraidenationale.cef.enrollment.domain.ExamStatus;

/** Issue d'une session à partir de ce qui est stocké (colonne {@code passed}, absence). */
public final class ExamSessionResult {

    private ExamSessionResult() {
    }

    public static ExamResult of(ExamSession s) {
        if (s.getFinalExamStatus() == ExamStatus.ABSENT) {
            return ExamResult.ABSENT;
        }
        if (s.getPassed() != null) {
            return s.getPassed() ? ExamResult.PASSED : ExamResult.FAILED;
        }
        return ExamResult.INCOMPLETE;
    }
}
