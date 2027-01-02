package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.school.GraduationRequirement;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 한 학생에게 적용되는 졸업요건 숫자 모음.
 * VERIFIED 규칙만 받아서 만들고, 없는 값은 null 로 둔다 (= 확인 안 된 기준이라 계산하지 않음).
 */
public final class GraduationRuleSet {

    private final Map<String, Double> values;

    private GraduationRuleSet(Map<String, Double> values) {
        this.values = values;
    }

    public static GraduationRuleSet of(Map<String, Double> values) {
        return new GraduationRuleSet(new HashMap<>(values));
    }

    public static GraduationRuleSet from(List<GraduationRequirement> requirements, int admissionYear, String unitId,
                                         String completionType) {
        Map<String, Double> values = new HashMap<>();
        requirements.stream()
                .filter(r -> GraduationRequirement.VERIFIED.equals(r.getVerificationStatus()))
                .filter(r -> r.appliesTo(admissionYear, unitId))
                .filter(r -> r.getCompletionType() == null || r.getCompletionType().equals(completionType))
                // 학과 전용 규칙 > 공통 규칙, 이수유형 지정 규칙 > 공통 규칙 순으로 덮어쓴다
                .sorted(Comparator.comparingInt(GraduationRuleSet::specificity))
                .forEach(r -> values.put(r.getRequirementKey(), r.getRequirementValue().doubleValue()));
        // 교양 총학점은 학번별 교양 기준(19~23학번 28, 24학번 이후 31)을 따른다
        var ge = com.boogilog.api.roadmap.gened.GeneralEducationRules.select(admissionYear, null);
        if (ge != null) {
            values.put(RequirementKey.GENERAL_CREDITS, ge.totalMin());
        }
        values.putIfAbsent(RequirementKey.CAPSTONE_REQUIRED,
                admissionYear >= Capstone.FROM_ADMISSION_YEAR ? 1.0 : 0.0);
        return new GraduationRuleSet(values);
    }

    private static int specificity(GraduationRequirement r) {
        return (r.getAcademicUnitId() != null ? 2 : 0) + (r.getCompletionType() != null ? 1 : 0);
    }

    /** 없으면 null */
    public Double get(String key) {
        return values.get(key);
    }

    public boolean capstoneRequired() {
        return values.getOrDefault(RequirementKey.CAPSTONE_REQUIRED, 0.0) != 0;
    }

    /** 전기·전필 초과분을 전선으로 인정하는지 (0 이라고 적혀 있을 때만 인정하지 않음) */
    public boolean coreExcessCountsAsElective() {
        return values.getOrDefault(RequirementKey.CORE_EXCESS_AS_ELECTIVE, 1.0) != 0;
    }
}
