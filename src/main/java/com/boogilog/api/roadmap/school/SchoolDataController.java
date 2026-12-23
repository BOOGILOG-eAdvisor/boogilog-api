package com.boogilog.api.roadmap.school;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.school.dto.CurriculumCourseResponse;
import com.boogilog.api.roadmap.school.dto.UnitResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 학교 데이터 조회: 학과·트랙 목록, 트랙 교육과정 */
@RestController
@RequiredArgsConstructor
public class SchoolDataController {

    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;

    /** GET /units?college=IT공과대학 */
    @GetMapping("/units")
    public List<UnitResponse> units(@RequestParam(required = false) String college) {
        List<AcademicUnit> units = college == null
                ? unitRepository.findAll(org.springframework.data.domain.Sort.by("unitId"))
                : unitRepository.findByCollegeNameOrderByUnitId(college);
        Set<String> withCurriculum = new HashSet<>(curriculumRepository.findUnitIdsWithCurriculum());
        return units.stream().map(u -> UnitResponse.of(u, withCurriculum.contains(u.getUnitId()))).toList();
    }

    /** GET /units/{unitId}/curriculum : 권장 학년·학기 순 */
    @GetMapping("/units/{unitId}/curriculum")
    public List<CurriculumCourseResponse> curriculum(@PathVariable String unitId) {
        if (!unitRepository.existsById(unitId)) {
            throw ApiException.notFound("UNIT_NOT_FOUND", "학과·트랙을 찾을 수 없어요");
        }
        return curriculumRepository
                .findByAcademicUnitIdOrderByRecommendedYearAscRecommendedSemesterAscSourceRowAsc(unitId)
                .stream().map(CurriculumCourseResponse::of).toList();
    }
}
