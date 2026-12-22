package com.boogilog.api.roadmap.check;

import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.check.RoadmapChecker.Block;
import com.boogilog.api.roadmap.check.RoadmapChecker.Input;
import com.boogilog.api.roadmap.check.RoadmapChecker.Item;
import com.boogilog.api.roadmap.check.RoadmapChecker.Severity;
import com.boogilog.api.roadmap.check.RoadmapChecker.Taken;
import com.boogilog.api.roadmap.check.RoadmapChecker.Type;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker.Shortfall;
import com.boogilog.api.roadmap.graduation.Term;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RoadmapCheckerTest {

    private static final double[] CAPS = caps(6);

    private static double[] caps(double v) {
        double[] c = new double[8];
        Arrays.fill(c, v);
        return c;
    }

    private static Block course(long id, int year, int sem, String code) {
        return new Block(id, year, sem, "COURSE", code, code + "과목", 3, 0, "PLANNED");
    }

    private static Block program(long id, int year, int sem, double points) {
        return new Block(id, year, sem, "EXTRACURRICULAR", null, "비교과" + id, 0, points, "PLANNED");
    }

    /** 2025 입학, 2026-1(2학년 1학기)부터 계획 */
    private static List<Item> run(List<Block> blocks, List<Taken> taken, Map<String, List<String>> prereq,
                                  double carry, List<Shortfall> shortfalls) {
        return RoadmapChecker.check(new Input(2025, new Term(2026, 1), blocks, taken,
                Map.of("S1", Set.of(1), "BOTH", Set.of(1, 2)), Set.of("S1", "BOTH", "NONE", "P", "Q"), prereq,
                Map.of("P", "선수P"), CAPS, carry, 200.0, shortfalls));
    }

    @Test
    @DisplayName("1학기에만 열린 과목을 2학기에 넣으면 경고, 개설 기록이 없으면 안내")
    void offering() {
        List<Item> items = run(List.of(course(1, 2, 2, "S1"), course(2, 2, 2, "BOTH"), course(3, 3, 1, "NONE")),
                List.of(), Map.of(), 0, List.of());
        assertThat(items).extracting(Item::type, Item::severity, Item::blockId).containsExactly(
                org.assertj.core.groups.Tuple.tuple(Type.OFFERING, Severity.WARNING, 1L),
                org.assertj.core.groups.Tuple.tuple(Type.OFFERING, Severity.INFO, 3L));
        assertThat(items.get(0).message()).isEqualTo("'S1과목' 2026년엔 1학기에만 열렸어요. 2학기엔 안 열릴 수 있어요");
    }

    @Test
    @DisplayName("앞으로의 학기가 한도를 넘으면 오류, 지난 학기는 검사 안 함")
    void creditLimit() {
        List<Block> blocks = List.of(
                new Block(1L, 1, 1, "COURSE", "X1", "X1", 9, 0, "COMPLETED"),   // 지난 학기 9학점: 검사 안 함
                course(2, 2, 1, "BOTH"), course(3, 2, 1, "Q"), course(4, 2, 1, "P"));
        List<Item> items = run(blocks, List.of(), Map.of(), 0, List.of()).stream()
                .filter(i -> i.type() == Type.CREDIT_LIMIT).toList();
        assertThat(items).hasSize(1);
        assertThat(items.get(0).message()).isEqualTo("2학년 1학기가 9학점이에요. 한도 6학점을 넘어요");
        assertThat(items.get(0).severity()).isEqualTo(Severity.ERROR);
    }

    @Test
    @DisplayName("선수과목: 앞 학기에 들었거나 계획했으면 통과, 같은 학기·뒤 학기거나 없으면 오류")
    void prerequisites() {
        Map<String, List<String>> prereq = Map.of("Q", List.of("P"));
        // 앞 학기(1-2)에 들었음 → 통과
        assertThat(run(List.of(course(1, 2, 1, "Q")), List.of(new Taken("P", new Term(2025, 2))), prereq, 0,
                List.of())).noneMatch(i -> i.type() == Type.PREREQUISITE);
        // 같은 학기에 계획 → 오류
        assertThat(run(List.of(course(1, 2, 1, "Q"), course(2, 2, 1, "P")), List.of(), prereq, 0, List.of()))
                .filteredOn(i -> i.type() == Type.PREREQUISITE).extracting(Item::message)
                .containsExactly("'Q과목' 선수과목 '선수P'을(를) 이 과목보다 앞 학기에 들어야 해요");
        // 아예 없음 → 오류
        assertThat(run(List.of(course(1, 2, 1, "Q")), List.of(), prereq, 0, List.of()))
                .filteredOn(i -> i.type() == Type.PREREQUISITE).extracting(Item::message)
                .containsExactly("'Q과목' 선수과목 '선수P'이(가) 로드맵에 없어요");
    }

    @Test
    @DisplayName("비교과: 200P 넘으면 이월 안내, 이월 한도도 넘으면 경고")
    void extraPoints() {
        List<Item> items = run(List.of(program(1, 2, 1, 250), program(2, 2, 2, 450)), List.of(), Map.of(), 0,
                List.of());
        assertThat(items).filteredOn(i -> i.type() == Type.EXTRA_POINTS).extracting(Item::severity, Item::message)
                .containsExactly(
                        // 2-2: 450 + 이월 50 = 500 → 200 인정, 200 이월, 100 버려짐
                        org.assertj.core.groups.Tuple.tuple(Severity.WARNING,
                                "2학년 2학기 비교과 100P는 이월 한도(200P)도 넘어서 인정받지 못해요"),
                        org.assertj.core.groups.Tuple.tuple(Severity.INFO,
                                "2학년 1학기 비교과 50P는 한도(200P)를 넘어 다음 학기로 이월돼요"));
    }

    @Test
    @DisplayName("이미 들은 과목이나 같은 과목 두 번은 경고, 졸업요건 부족도 같이")
    void duplicateAndGraduation() {
        List<Item> items = run(List.of(course(1, 2, 1, "BOTH"), course(2, 2, 2, "BOTH"), course(3, 3, 1, "P")),
                List.of(new Taken("P", new Term(2025, 1))), Map.of(), 0,
                List.of(new Shortfall("TOTAL", null, 3, "졸업학점 3학점이 모자라요")));
        assertThat(items).filteredOn(i -> i.type() == Type.DUPLICATE).extracting(Item::blockId)
                .containsExactly(2L, 3L);
        assertThat(items).filteredOn(i -> i.type() == Type.GRADUATION).extracting(Item::message)
                .containsExactly("졸업학점 3학점이 모자라요");
    }
}
