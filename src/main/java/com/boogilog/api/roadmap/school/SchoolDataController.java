package com.boogilog.api.roadmap.school;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.school.dto.CourseResponse;
import com.boogilog.api.roadmap.school.dto.CurriculumCourseResponse;
import com.boogilog.api.roadmap.school.dto.ProgramResponse;
import com.boogilog.api.roadmap.school.dto.UnitResponse;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 학교 데이터 조회: 학과·트랙 목록, 트랙 교육과정, 과목·비교과 검색 */
@RestController
@RequiredArgsConstructor
public class SchoolDataController {

    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final CourseSearchService courseSearchService;
    private final ProgramSearchService programSearchService;

    /** GET /units?college=IT공과대학 */
    @GetMapping("/units")
    public List<UnitResponse> units(@RequestParam(required = false) String college) {
        List<AcademicUnit> units = college == null
                ? unitRepository.findAll(org.springframework.data.domain.Sort.by("unitId"))
                : unitRepository.findByCollegeNameOrderByUnitId(college);
        Set<String> withCurriculum = new HashSet<>(curriculumRepository.findUnitIdsWithCurriculum());
        List<AcademicUnit> all = unitRepository.findAll();
        return units.stream().map(u -> UnitResponse.of(u, withCurriculum.contains(u.getUnitId())
                || (u.isTrackParent() && children(u, all).stream().anyMatch(withCurriculum::contains)))).toList();
    }

    /** GET /units/{unitId}/curriculum : 권장 학년·학기 순 */
    @GetMapping("/units/{unitId}/curriculum")
    public List<CurriculumCourseResponse> curriculum(@PathVariable String unitId) {
        AcademicUnit unit = unitRepository.findById(unitId)
                .orElseThrow(() -> ApiException.notFound("UNIT_NOT_FOUND", "학과·트랙을 찾을 수 없어요"));
        if (unit.isTrackParent()) {
            // 학부는 아래 트랙 교육과정을 합친다. 같은 과목은 한 번만
            Set<String> seen = new HashSet<>();
            return curriculumRepository.findByAcademicUnitIdIn(children(unit, unitRepository.findAll())).stream()
                    .sorted(Comparator.comparing(CurriculumCourse::getRecommendedYear, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(CurriculumCourse::getRecommendedSemester, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(CurriculumCourse::getAcademicUnitId)
                            .thenComparing(CurriculumCourse::getSourceRow, Comparator.nullsLast(Comparator.naturalOrder())))
                    .filter(c -> seen.add(c.getCourseCode() == null ? c.getReportedCourseName() : c.getCourseCode()))
                    .map(CurriculumCourseResponse::of).toList();
        }
        return curriculumRepository
                .findByAcademicUnitIdOrderByRecommendedYearAscRecommendedSemesterAscSourceRowAsc(unitId)
                .stream().map(CurriculumCourseResponse::of).toList();
    }

    private static List<String> children(AcademicUnit parent, List<AcademicUnit> all) {
        return all.stream().filter(u -> u.isTrack() && parent.getDepartmentName().equals(u.getDepartmentName()))
                .map(AcademicUnit::getUnitId).toList();
    }

    /** GET /courses?keyword=웹&semester=2026-2 : 과목명·과목코드로 찾기. semester 는 그 학기에 열린 과목만 */
    @GetMapping("/courses")
    public List<CourseResponse> courses(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String semester,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return courseSearchService.search(keyword, semester, page, size);
    }

    /**
     * GET /programs?keyword=코딩&category=전공역량강화&minPoints=10&maxPoints=30&mode=ONLINE
     * category 는 지원영역이나 활동형태(공모전·대회), mode 는 ONLINE·OFFLINE·MIXED
     */
    @GetMapping("/programs")
    public List<ProgramResponse> programs(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String category,
                                          @RequestParam(required = false) Integer minPoints,
                                          @RequestParam(required = false) Integer maxPoints,
                                          @RequestParam(required = false) DeliveryMode mode,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return programSearchService.search(keyword, category, minPoints, maxPoints, mode, page, size);
    }
}
