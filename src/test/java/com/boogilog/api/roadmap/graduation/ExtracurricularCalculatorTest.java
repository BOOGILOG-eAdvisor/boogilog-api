package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.Fixtures.program;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExtracurricularCalculatorTest {

    @Test
    @DisplayName("학기당 200P 까지만 인정하고 넘친건 200P 한도로 이월")
    void capsPerSemesterAndCarriesOver() {
        var r = ExtracurricularCalculator.calculate(List.of(
                program(2025, 1, 250),   // 200 인정, 50 이월
                // 2025-2 활동 없음 → 이월 50 인정
                program(2026, 1, 500),   // 200 인정, 300 남지만 200만 이월
                program(2026, 2, 30)     // 30 + 이월 200 = 230 → 200 인정, 30 이월
        ), new Term(2026, 2), 200.0);

        assertThat(r.earnedTotal()).isEqualTo(780);
        assertThat(r.recognizedTotal()).isEqualTo(650);
        assertThat(r.recognizedThisSemester()).isEqualTo(200);
        assertThat(r.carryOver()).isEqualTo(30);
    }

    @Test
    @DisplayName("기록이 없으면 모두 0")
    void zeroWhenNoRecords() {
        var r = ExtracurricularCalculator.calculate(List.of(), new Term(2026, 2), 200.0);
        assertThat(r.recognizedTotal()).isZero();
    }

    @Test
    @DisplayName("학기는 3월과 9월에 바뀐다")
    void semesterChangesInMarchAndSeptember() {
        assertThat(Term.of(java.time.LocalDate.of(2026, 12, 21))).isEqualTo(new Term(2026, 2));
        assertThat(Term.of(java.time.LocalDate.of(2027, 2, 1))).isEqualTo(new Term(2026, 2));
        assertThat(Term.of(java.time.LocalDate.of(2027, 3, 2))).isEqualTo(new Term(2027, 1));
    }
}
