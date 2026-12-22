package com.boogilog.api.roadmap.check;

import com.boogilog.api.roadmap.graduation.GraduationGapChecker.Shortfall;
import com.boogilog.api.roadmap.graduation.Term;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 로드맵 검사 (순수 로직, DB 없이 테스트 가능). 이슈 #1 의 필터링 경고.
 *
 * 1. 개설 학기   : 2026년에 1학기에만 열린 과목을 2학기에 넣으면 경고, 개설 기록이 없으면 안내
 * 2. 학기당 학점 : 앞으로의 학기 학점이 한도(18, 성적우수 첫 학기 21)를 넘으면 오류
 * 3. 선수과목    : VERIFIED 선수과목을 그 전 학기까지 안 들었거나 계획에 없으면 오류
 * 4. 비교과      : 학기당 200P 넘는 계획은 이월 안내, 이월 한도(200P)도 넘으면 경고
 * 5. 중복        : 이미 들은 과목을 또 계획했거나, 같은 과목을 두 번 넣으면 경고
 * 6. 졸업요건    : GraduationGapChecker 의 부족 항목을 경고로
 */
public final class RoadmapChecker {

    private RoadmapChecker() {
    }

    public enum Severity { ERROR, WARNING, INFO }

    public enum Type { OFFERING, CREDIT_LIMIT, PREREQUISITE, EXTRA_POINTS, DUPLICATE, GRADUATION }

    public record Item(Type type, Severity severity, Long blockId, Integer year, Integer semester,
                       String courseCode, String message) {
    }

    /** 검사할 블록. status 는 COMPLETED / IN_PROGRESS / PLANNED */
    public record Block(Long id, int year, int semester, String blockType, String courseCode, String title,
                        double credits, double points, String status) {

        boolean planned() {
            return "PLANNED".equals(status);
        }
    }

    /** 이미 들었거나 듣는 중인 과목 (학년·학기는 실제 연도 기준) */
    public record Taken(String courseCode, Term term) {
    }

    public record Input(int admissionYear, Term firstPlannableTerm, List<Block> blocks, List<Taken> taken,
                        Map<String, Set<Integer>> offeredSemesters, Set<String> knownCourses,
                        Map<String, List<String>> prerequisites, Map<String, String> courseNames,
                        double[] semesterCaps, double carryOverPoints, Double pointsCap,
                        List<Shortfall> shortfalls) {
    }

    public static List<Item> check(Input in) {
        List<Item> items = new ArrayList<>();
        int firstSlot = slot(in, in.firstPlannableTerm());

        // 같은 학기 안 블록 순서대로
        List<Block> blocks = in.blocks().stream()
                .sorted(Comparator.comparingInt((Block b) -> slot(b)).thenComparing(b -> b.id() == null ? 0 : b.id()))
                .toList();

        Map<String, Term> takenAt = new HashMap<>();
        in.taken().forEach(t -> takenAt.merge(t.courseCode(), t.term(), (a, b) -> a.compareTo(b) <= 0 ? a : b));
        Map<String, Integer> plannedAt = new HashMap<>();
        for (Block b : blocks) {
            if (b.planned() && b.courseCode() != null) {
                plannedAt.merge(b.courseCode(), slot(b), Math::min);
            }
        }

        Set<String> seenPlanned = new HashSet<>();
        for (Block b : blocks) {
            if (!b.planned() || !"COURSE".equals(b.blockType()) || b.courseCode() == null) {
                continue;
            }
            String code = b.courseCode();

            // 5. 중복
            if (takenAt.containsKey(code)) {
                items.add(item(Type.DUPLICATE, Severity.WARNING, b, "이미 들은(듣는 중인) 과목이에요. 재수강이 아니면 빼 주세요"));
            } else if (!seenPlanned.add(code)) {
                items.add(item(Type.DUPLICATE, Severity.WARNING, b, "로드맵에 같은 과목이 두 번 있어요"));
            }

            // 1. 개설 학기
            Set<Integer> offered = in.offeredSemesters().get(code);
            if (offered != null && !offered.isEmpty() && !offered.contains(b.semester())) {
                int other = offered.iterator().next();
                items.add(item(Type.OFFERING, Severity.WARNING, b,
                        "2026년엔 " + other + "학기에만 열렸어요. " + b.semester() + "학기엔 안 열릴 수 있어요"));
            } else if ((offered == null || offered.isEmpty()) && in.knownCourses().contains(code)) {
                items.add(item(Type.OFFERING, Severity.INFO, b, "2026년 개설 기록이 없어요. 열리는지 확인해 보세요"));
            }

            // 3. 선수과목
            for (String pre : in.prerequisites().getOrDefault(code, List.of())) {
                String preName = in.courseNames().getOrDefault(pre, pre);
                Term taken = takenAt.get(pre);
                Integer plannedSlot = plannedAt.get(pre);
                boolean before = (taken != null && slot(in, taken) < slot(b))
                        || (plannedSlot != null && plannedSlot < slot(b));
                if (before) {
                    continue;
                }
                String msg = taken != null || plannedSlot != null
                        ? "선수과목 '" + preName + "'을(를) 이 과목보다 앞 학기에 들어야 해요"
                        : "선수과목 '" + preName + "'이(가) 로드맵에 없어요";
                items.add(item(Type.PREREQUISITE, Severity.ERROR, b, msg));
            }
        }

        // 2. 학기당 학점 (앞으로의 학기만)
        Map<Integer, Double> credits = new TreeMap<>();
        Map<Integer, Double> points = new TreeMap<>();
        for (Block b : blocks) {
            credits.merge(slot(b), b.credits(), Double::sum);
            if (b.planned() && "EXTRACURRICULAR".equals(b.blockType())) {
                points.merge(slot(b), b.points(), Double::sum);
            }
        }
        credits.forEach((s, c) -> {
            if (s >= firstSlot && s < in.semesterCaps().length && c > in.semesterCaps()[s]) {
                items.add(new Item(Type.CREDIT_LIMIT, Severity.ERROR, null, year(s), semester(s), null,
                        year(s) + "학년 " + semester(s) + "학기가 " + fmt(c) + "학점이에요. 한도 "
                                + fmt(in.semesterCaps()[s]) + "학점을 넘어요"));
            }
        });

        // 4. 비교과 포인트: 지금까지의 이월분에서 시작해 앞으로의 학기 계획을 차례로
        if (in.pointsCap() != null) {
            double cap = in.pointsCap();
            double carry = in.carryOverPoints();
            for (int s = Math.max(0, firstSlot); s < 8; s++) {
                double plannedPoints = points.getOrDefault(s, 0.0);
                double available = plannedPoints + carry;
                double over = Math.max(0, available - cap);
                double nextCarry = Math.min(cap, over);
                double lost = over - nextCarry;
                if (plannedPoints > 0 && over > 0) {
                    items.add(new Item(Type.EXTRA_POINTS, lost > 0 ? Severity.WARNING : Severity.INFO, null, year(s),
                            semester(s), null, lost > 0
                            ? year(s) + "학년 " + semester(s) + "학기 비교과 " + fmt(lost) + "P는 이월 한도("
                                    + fmt(cap) + "P)도 넘어서 인정받지 못해요"
                            : year(s) + "학년 " + semester(s) + "학기 비교과 " + fmt(over) + "P는 한도("
                                    + fmt(cap) + "P)를 넘어 다음 학기로 이월돼요"));
                }
                carry = nextCarry;
            }
        }

        // 6. 졸업요건
        for (Shortfall sf : in.shortfalls()) {
            items.add(new Item(Type.GRADUATION, Severity.WARNING, null, null, null,
                    "REQUIRED_COURSE".equals(sf.area()) ? sf.target() : null, sf.message()));
        }

        items.sort(Comparator.comparingInt((Item i) -> i.severity().ordinal())
                .thenComparingInt(i -> i.year() == null ? 99 : i.year() * 2 + i.semester()));
        return items;
    }

    private static Item item(Type type, Severity severity, Block b, String message) {
        return new Item(type, severity, b.id(), b.year(), b.semester(), b.courseCode(),
                "'" + b.title() + "' " + message);
    }

    private static int slot(Block b) {
        return (b.year() - 1) * 2 + (b.semester() - 1);
    }

    private static int slot(Input in, Term t) {
        return (t.year() - in.admissionYear()) * 2 + (t.semester() - 1);
    }

    private static int year(int slot) {
        return slot / 2 + 1;
    }

    private static int semester(int slot) {
        return slot % 2 + 1;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
