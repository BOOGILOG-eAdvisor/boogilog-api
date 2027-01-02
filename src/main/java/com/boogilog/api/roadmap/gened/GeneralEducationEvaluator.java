package com.boogilog.api.roadmap.gened;

import com.boogilog.api.roadmap.gened.GeneralEducationCatalog.Course;
import com.boogilog.api.roadmap.gened.GeneralEducationRules.Group;
import com.boogilog.api.roadmap.gened.GeneralEducationRules.Rule;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse.AreaStatus;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse.Evaluation;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse.GroupStatus;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse.Option;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 교양 졸업요건 계산 (DB 없이 순수 계산).
 * - 같은 과목코드는 한 번만 센다 (재수강).
 * - 한 과목의 학점은 교필·선필교·자율 중 한 곳에만 넣는다.
 * - 영역이 확인 안 된 선필교·조건부 구과목은 영역에 넣지 않고 reviewCourses 로 돌려준다 (총 교양학점에는 넣음).
 */
public final class GeneralEducationEvaluator {

    private GeneralEducationEvaluator() {
    }

    /** 계산에 넣을 과목 하나. category 는 이수 기록에 적힌 이수구분 (교양/전기/...), 없으면 null */
    public record Taken(String code, String name, double credits, Integer year, String category) {
    }

    public static Evaluation evaluate(Rule rule, List<Taken> taken, GeneralEducationCatalog catalog) {
        Map<String, Taken> unique = new LinkedHashMap<>();
        for (Taken t : taken) {
            String key = t.code() != null ? t.code().trim().toUpperCase() : "NAME:" + t.name();
            unique.putIfAbsent(key, t);
        }

        Map<String, String> groupDoneBy = new LinkedHashMap<>();
        double requiredCredits = 0;
        Map<String, Double> areaCredits = new LinkedHashMap<>();
        Map<String, List<String>> areaCourses = new LinkedHashMap<>();
        GeneralEducationCatalog.AREA_ORDER.forEach(a -> {
            areaCredits.put(a, 0.0);
            areaCourses.put(a, new ArrayList<>());
        });
        double distribution = 0;
        double total = 0;
        double flexible = 0;
        List<String> review = new ArrayList<>();
        Set<String> imaginansAsGeneral = new HashSet<>();
        boolean imagination = rule.exception() != null;
        if (imagination) {
            imaginansAsGeneral.add("GEN0924");
        }

        for (Map.Entry<String, Taken> e : unique.entrySet()) {
            String code = e.getKey().startsWith("NAME:") ? null : e.getKey();
            Taken t = e.getValue();
            Course c = code == null ? null : catalog.find(code).orElse(null);
            boolean general = c != null || (t.category() != null && t.category().startsWith("교"));
            if (!general) {
                continue;
            }
            double credits = t.credits() > 0 ? t.credits() : c != null ? c.credits() : 0;
            String name = c != null ? c.name() : t.name();
            total += credits;

            Group group = code == null ? null : rule.groups().stream()
                    .filter(g -> g.codes().contains(code)).findFirst().orElse(null);
            if (group != null && !groupDoneBy.containsKey(group.id())) {
                groupDoneBy.put(group.id(), name);
                requiredCredits += credits;
                continue;
            }
            if (code != null && rule.groups().stream().anyMatch(g -> g.reviewCodes().contains(code))) {
                review.add(name + " (교필 인정 여부 학적부 확인)");
                flexible += credits;
                continue;
            }

            String area = null;
            boolean needsReview = false;
            if (c != null && c.distribution() && !imaginansAsGeneral.contains(code)) {
                area = c.area();
                needsReview = area == null;
            } else if (code != null && rule.legacyBefore() != null && t.year() != null && t.year() < rule.legacyBefore()) {
                var legacy = catalog.legacyArea(code).orElse(null);
                if (legacy != null) {
                    if (legacy.automatic()) {
                        area = legacy.area();
                    } else {
                        needsReview = true;
                    }
                }
            }
            if (area != null) {
                areaCredits.merge(area, credits, Double::sum);
                areaCourses.get(area).add(name);
                distribution += credits;
            } else {
                if (needsReview) {
                    review.add(name + (c != null && c.areaCandidate() != null
                            ? " (영역 후보: " + GeneralEducationCatalog.areaName(c.areaCandidate()) + ", 학교 확인 필요)"
                            : " (영역 미확인, 학교 확인 필요)"));
                }
                flexible += credits;
            }
        }

        List<GroupStatus> groups = new ArrayList<>();
        for (Group g : rule.groups()) {
            List<Option> options = g.codes().stream()
                    .map(code -> new Option(code, catalog.find(code).map(Course::name).orElse(code),
                            g.credits().getOrDefault(code, 0.0)))
                    .toList();
            groups.add(new GroupStatus(g.id(), g.label(), groupDoneBy.containsKey(g.id()), groupDoneBy.get(g.id()), options));
        }
        List<AreaStatus> areas = GeneralEducationCatalog.AREA_ORDER.stream()
                .map(a -> new AreaStatus(a, GeneralEducationCatalog.areaName(a), areaCredits.get(a) > 0,
                        round(areaCredits.get(a)), List.copyOf(areaCourses.get(a))))
                .toList();
        int areasDone = (int) areas.stream().filter(AreaStatus::done).count();

        List<String> shortfalls = new ArrayList<>();
        groups.stream().filter(g -> !g.done()).forEach(g -> shortfalls.add("교필 " + g.label() + "을(를) 들어야 해요"));
        if (rule.requiredMin() != null && requiredCredits < rule.requiredMin() && groups.stream().allMatch(GroupStatus::done)) {
            shortfalls.add("교필 학점이 " + fmt(rule.requiredMin() - requiredCredits) + "학점 모자라요");
        }
        if (areasDone < rule.areasMin()) {
            List<String> missing = areas.stream().filter(a -> !a.done()).map(a -> shortName(a.name())).toList();
            shortfalls.add("선필교 " + (rule.areasMin() - areasDone) + "개 영역 더 들어야 해요 (남은 영역: "
                    + String.join(", ", missing) + ")");
        }
        if (rule.distributionMin() != null && distribution < rule.distributionMin()) {
            shortfalls.add("선필교 학점이 " + fmt(rule.distributionMin() - distribution) + "학점 모자라요");
        }
        if (total < rule.totalMin()) {
            shortfalls.add("교양 총 " + fmt(rule.totalMin() - total) + "학점 더 필요해요");
        }

        return new Evaluation(groups, round(requiredCredits), rule.requiredMin(), areas, areasDone, rule.areasMin(),
                round(distribution), rule.distributionMin(), round(flexible), round(total), rule.totalMin(),
                review, shortfalls, shortfalls.isEmpty(), !review.isEmpty());
    }

    static String shortName(String areaName) {
        return areaName == null ? "" : areaName.replace(" 상상력", "").replace("적", "");
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static String fmt(double v) {
        double r = round(v);
        return r == Math.floor(r) ? String.valueOf((long) r) : String.valueOf(r);
    }
}
