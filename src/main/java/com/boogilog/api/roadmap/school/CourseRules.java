package com.boogilog.api.roadmap.school;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 과목의 개설 학기·선수과목·이름을 한 번에 불러온다 (로드맵 검사와 Fork 가 같이 쓴다) */
@Component
@RequiredArgsConstructor
public class CourseRules {

    private final CourseCatalogRepository catalogRepository;
    private final CourseOfferingRepository offeringRepository;
    private final CoursePrerequisiteRepository prerequisiteRepository;

    /**
     * offered: 가장 최근 해(지금은 2026)에 열린 학기. names: 과목 마스터에 있는 과목만.
     * prerequisites: VERIFIED 만.
     */
    public record Rules(int offeringYear, Map<String, Set<Integer>> offered, Map<String, List<String>> prerequisites,
                        Map<String, String> names) {

        public Set<Integer> offeredSemesters(String code) {
            return code == null ? Set.of() : offered.getOrDefault(code, Set.of());
        }

        /** 과목 마스터에는 있는데 최근 해에 열린 기록이 없음 (마스터에 없는 과목은 모르는 것이라 false) */
        public boolean notOffered(String code) {
            return code != null && names.containsKey(code) && offeredSemesters(code).isEmpty();
        }
    }

    public Rules load() {
        List<CourseOffering> offerings = offeringRepository.findAll();
        int latestYear = offerings.stream().mapToInt(CourseOffering::getAcademicYear).max().orElse(0);
        Map<String, Set<Integer>> offered = offerings.stream()
                .filter(o -> o.getAcademicYear() == latestYear)
                .collect(Collectors.groupingBy(CourseOffering::getCourseCode,
                        Collectors.mapping(CourseOffering::getSemester, Collectors.toCollection(TreeSet::new))));

        Map<String, List<String>> prerequisites = new HashMap<>();
        prerequisiteRepository.findByVerificationStatus(GraduationRequirement.VERIFIED).forEach(p ->
                prerequisites.computeIfAbsent(p.getCourseCode(), k -> new ArrayList<>()).add(p.getPrerequisiteCode()));

        Map<String, String> names = new HashMap<>();
        catalogRepository.findAll().forEach(c -> names.put(c.getCourseCode(), c.getCourseName()));
        return new Rules(latestYear, offered, prerequisites, names);
    }
}
