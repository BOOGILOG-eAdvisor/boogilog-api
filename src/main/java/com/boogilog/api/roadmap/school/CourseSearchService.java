package com.boogilog.api.roadmap.school;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.school.dto.CourseResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseSearchService {

    private static final Pattern SEMESTER = Pattern.compile("(\\d{4})-([12])");
    /** 교양 과목코드 앞부분. 2026-2 수강신청책자에서 '교양교육과정'에 있는 과목코드가 모두 이 셋으로 시작한다 */
    private static final List<String> GENERAL_PREFIXES = List.of("GEN", "REQ", "U12");
    /** GEN 으로 시작하지만 책자에 Micro Degree 과정으로만 나와서 교양인지 알 수 없는 과목 */
    private static final Set<String> NOT_SURE_GENERAL = Set.of("GEN1036", "GEN1037");

    private final CourseCatalogRepository catalogRepository;
    private final CourseOfferingRepository offeringRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final AcademicUnitRepository unitRepository;
    private final com.boogilog.api.roadmap.gened.GeneralEducationCatalog generalEducation;
    private final PastCourseCatalog pastCourses;

    @Transactional(readOnly = true)
    public List<CourseResponse> search(String keyword, String semester, int page, int size) {
        Integer year = null;
        Integer term = null;
        if (semester != null && !semester.isBlank()) {
            Matcher m = SEMESTER.matcher(semester.trim());
            if (!m.matches()) {
                throw ApiException.invalid("학기는 2026-2처럼 적어 주세요");
            }
            year = Integer.valueOf(m.group(1));
            term = Integer.valueOf(m.group(2));
        }
        List<CourseCatalog> found = catalogRepository.search(PageParams.normalize(keyword), year, term,
                PageParams.of(page, size));
        if (found.isEmpty()) {
            return List.of();
        }
        List<String> codes = found.stream().map(CourseCatalog::getCourseCode).toList();
        Map<String, List<String>> offered = offeringRepository
                .findByCourseCodeInOrderByAcademicYearAscSemesterAsc(codes).stream()
                .collect(Collectors.groupingBy(CourseOffering::getCourseCode,
                        Collectors.mapping(o -> o.getAcademicYear() + "-" + o.getSemester(), Collectors.toList())));
        Map<String, List<CurriculumCourse>> curriculum = curriculumRepository.findByCourseCodes(codes).stream()
                .collect(Collectors.groupingBy(CurriculumCourse::getCourseCode));
        Set<String> unitIds = curriculum.values().stream().flatMap(List::stream)
                .map(CurriculumCourse::getAcademicUnitId).filter(id -> id != null).collect(Collectors.toSet());
        Map<String, String> unitNames = unitRepository.findAllById(unitIds).stream()
                .collect(Collectors.toMap(AcademicUnit::getUnitId, AcademicUnit::getDisplayName));

        return found.stream().map(c -> toResponse(c, offered.getOrDefault(c.getCourseCode(), List.of()),
                curriculum.getOrDefault(c.getCourseCode(), List.of()), unitNames)).toList();
    }

    private CourseResponse toResponse(CourseCatalog course, List<String> offered,
                                             List<CurriculumCourse> rows, Map<String, String> unitNames) {
        String code = course.getCourseCode();
        String name = course.getCourseName() != null || rows.isEmpty()
                ? course.getCourseName() : rows.get(0).getReportedCourseName();
        List<String> categories = rows.stream().map(CurriculumCourse::getCompletionCategory).distinct().toList();
        String category = categories.size() == 1 ? categories.get(0)
                : categories.isEmpty() && isGeneral(code) ? "교양" : null;
        List<BigDecimal> credits = rows.stream().map(CurriculumCourse::getCredits).distinct().toList();
        var ge = generalEducation.find(code).orElse(null);
        BigDecimal credit = credits.size() == 1 ? credits.get(0)
                : ge != null && ge.credits() > 0 ? BigDecimal.valueOf(ge.credits()) : null;
        if (category == null && ge != null && rows.isEmpty()) {
            category = "교양";
        }
        var past = pastCourses.find(code).orElse(null);
        if (past != null) {
            if (credit == null) {
                credit = past.credits();
            }
            if (category == null && rows.isEmpty()) {
                category = past.category();
            }
            if (offered.isEmpty()) {
                offered = past.terms();
            }
        }
        return new CourseResponse(code, name, category, credit, offered,
                rows.stream().filter(r -> r.getAcademicUnitId() != null)
                        .map(r -> new CourseResponse.Track(r.getAcademicUnitId(),
                                unitNames.getOrDefault(r.getAcademicUnitId(), r.getSourceUnitName()),
                                r.getCompletionCategory(), r.getRecommendedYear(), r.getRecommendedSemester()))
                        .toList());
    }

    private static boolean isGeneral(String code) {
        return GENERAL_PREFIXES.stream().anyMatch(code::startsWith) && !NOT_SURE_GENERAL.contains(code);
    }
}
