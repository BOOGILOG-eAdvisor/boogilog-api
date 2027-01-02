package com.boogilog.api.roadmap.gened;

import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.gened.GeneralEducationEvaluator.Taken;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse.Evaluation;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeneralEducationEvaluatorTest {

    private final GeneralEducationCatalog catalog = new GeneralEducationCatalog(null);

    private static Taken t(String code, double credits) {
        return new Taken(code, code, credits, 2025, "교양");
    }

    private static List<Taken> required24() {
        return new ArrayList<>(List.of(t("GEN0925", 3), t("REQ0311", 2), t("REQ0421", 2), t("GEN0926", 3), t("GEN0924", 3)));
    }

    @Test
    void catalogLoads() {
        assertThat(catalog.all()).hasSize(319);
        assertThat(catalog.find("GEN0404")).get().extracting(GeneralEducationCatalog.Course::area).isEqualTo("SOCIAL");
        assertThat(catalog.find("GEN0386")).get().extracting(GeneralEducationCatalog.Course::area).isNull();
    }

    @Test
    void y2024FailsWithThreeAreas() {
        List<Taken> list = required24();
        list.add(t("GEN0404", 3)); // 사회
        Evaluation e = GeneralEducationEvaluator.evaluate(GeneralEducationRules.Y2024, list, catalog);
        assertThat(e.requiredGroups()).allMatch(g -> g.done());
        assertThat(e.requiredCredits()).isEqualTo(13.0);
        assertThat(e.areasDone()).isEqualTo(1);
        assertThat(e.passed()).isFalse();
        assertThat(e.shortfalls()).anyMatch(s -> s.contains("영역"));
    }

    @Test
    void y2024MissingImaginans() {
        List<Taken> list = required24();
        list.removeIf(x -> x.code().equals("GEN0924"));
        Evaluation e = GeneralEducationEvaluator.evaluate(GeneralEducationRules.Y2024, list, catalog);
        assertThat(e.shortfalls()).anyMatch(s -> s.contains("한성 이마기난스"));
    }

    @Test
    void imaginationTalentUsesMajorExploration() {
        var rule = GeneralEducationRules.select(2025, "상상력인재학부");
        assertThat(rule.groups()).anyMatch(g -> g.id().equals("MAJOR_EXPLORATION"));
        assertThat(rule.groups()).noneMatch(g -> g.id().equals("IMAGINANS"));
    }

    @Test
    void y2019To2023LegacyAreaBefore2024() {
        var rule = GeneralEducationRules.select(2021, "컴퓨터공학부");
        List<Taken> list = new ArrayList<>(List.of(new Taken("GEN0654", "사회봉사Ⅰ", 1, 2022, "교양")));
        Evaluation e = GeneralEducationEvaluator.evaluate(rule, list, catalog);
        assertThat(e.areas()).anyMatch(a -> a.code().equals("ART") && a.done());
    }

    @Test
    void duplicateCountedOnce() {
        List<Taken> list = List.of(t("GEN0404", 3), t("GEN0404", 3));
        Evaluation e = GeneralEducationEvaluator.evaluate(GeneralEducationRules.Y2024, list, catalog);
        assertThat(e.totalCredits()).isEqualTo(3.0);
    }
}
