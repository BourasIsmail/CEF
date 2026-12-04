package ma.entraidenationale.cef.enrollment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import ma.entraidenationale.cef.enrollment.domain.ExamResult;
import ma.entraidenationale.cef.enrollment.service.ExamCalculator;
import ma.entraidenationale.cef.enrollment.service.ExamCalculator.Outcome;

class ExamCalculatorTest {

    private static final BigDecimal TEN = new BigDecimal("10");

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void absentWinsOverEverything() {
        Outcome o = ExamCalculator.compute(true, d("15"), d("15"), d("15"), TEN);
        assertThat(o.result()).isEqualTo(ExamResult.ABSENT);
        assertThat(o.passed()).isNull();
        assertThat(o.mention()).isNull();
    }

    @Test
    void missingAverageIsIncomplete() {
        assertThat(ExamCalculator.compute(false, d("12"), null, d("12"), TEN).result()).isEqualTo(ExamResult.INCOMPLETE);
        assertThat(ExamCalculator.compute(false, null, d("12"), d("12"), TEN).result()).isEqualTo(ExamResult.INCOMPLETE);
        assertThat(ExamCalculator.compute(false, d("12"), d("12"), null, TEN).result()).isEqualTo(ExamResult.INCOMPLETE);
    }

    @Test
    void passesAtThresholdWithMention() {
        Outcome o = ExamCalculator.compute(false, d("10"), d("10"), d("10.00"), TEN);
        assertThat(o.result()).isEqualTo(ExamResult.PASSED);
        assertThat(o.passed()).isTrue();
        assertThat(o.mention()).isEqualTo("مقبول");
        assertThat(ExamCalculator.compute(false, d("14"), d("14"), d("14"), TEN).mention()).isEqualTo("جيد");
        assertThat(ExamCalculator.compute(false, d("17"), d("17"), d("17"), TEN).mention()).isEqualTo("جيد جدا");
    }

    @Test
    void failsBelowThresholdAndHonoursCustomThreshold() {
        Outcome o = ExamCalculator.compute(false, d("9"), d("9.5"), d("9.99"), TEN);
        assertThat(o.result()).isEqualTo(ExamResult.FAILED);
        assertThat(o.passed()).isFalse();
        assertThat(o.mention()).isNull();
        assertThat(ExamCalculator.compute(false, d("9"), d("9"), d("9.5"), d("9")).result()).isEqualTo(ExamResult.PASSED);
    }
}
