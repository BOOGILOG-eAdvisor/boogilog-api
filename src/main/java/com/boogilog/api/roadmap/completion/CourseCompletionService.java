package com.boogilog.api.roadmap.completion;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.dto.CourseCompletionRequest;
import com.boogilog.api.roadmap.completion.dto.CourseCompletionResponse;
import com.boogilog.api.roadmap.plan.RoadmapBlockRepository;
import com.boogilog.api.roadmap.school.CourseCatalog;
import com.boogilog.api.roadmap.school.CourseCatalogRepository;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseCompletionService {

    /** 학점을 어디서도 못 찾을 때 쓰는 값 (대부분 과목이 3학점) */
    public static final double DEFAULT_CREDITS = 3.0;

    private final CourseCompletionRepository completionRepository;
    private final CourseCatalogRepository catalogRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final RoadmapBlockRepository blockRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<CourseCompletionResponse> list(Long userId) {
        Map<String, Double> credits = curriculumCredits();
        return completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId).stream()
                .map(c -> CourseCompletionResponse.of(c, creditsOf(c, credits)))
                .toList();
    }

    @Transactional
    public CourseCompletionResponse add(Long userId, CourseCompletionRequest req) {
        String code = req.courseCode().trim().toUpperCase();
        if (!GradePoint.isValid(req.grade())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "성적은 A+, A0, B+ … F, P, NP 중 하나로 적어 주세요");
        }
        List<CourseCompletion> previous = completionRepository.findByUserIdAndReportedCourseCode(userId, code);
        boolean sameSemester = previous.stream().anyMatch(p ->
                p.getAcademicYear().equals(req.academicYear()) && p.getSemester().equals(req.semester()));
        if (sameSemester) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "같은 학기에 이미 추가한 과목이에요");
        }

        Optional<CourseCatalog> catalog = catalogRepository.findById(code);
        Optional<CurriculumCourse> curriculum = curriculumRepository.findAll().stream()
                .filter(c -> code.equals(c.getCourseCode())).findFirst();

        String name = firstNonBlank(req.courseName(),
                catalog.map(CourseCatalog::getCourseName).orElse(null),
                curriculum.map(CurriculumCourse::getReportedCourseName).orElse(null));
        if (name == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "학교 데이터에 없는 과목이에요. 과목명을 같이 적어 주세요");
        }
        String category = firstNonBlank(req.category(),
                curriculum.map(CurriculumCourse::getCompletionCategory).orElse(null));
        if (category == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "이수구분(교양·전기·전필·전선)을 같이 적어 주세요");
        }
        CompletionStatus status = req.status() == null ? CompletionStatus.COMPLETED : req.status();
        BigDecimal credits = req.credits() != null ? req.credits()
                : curriculum.map(CurriculumCourse::getCredits).orElse(BigDecimal.valueOf(DEFAULT_CREDITS));

        CourseCompletion saved = completionRepository.save(CourseCompletion.builder()
                .userId(userId)
                .courseCode(catalog.isPresent() ? code : null)
                .reportedCourseCode(code)
                .courseNameSnapshot(name)
                .academicYear(req.academicYear())
                .semester(req.semester())
                .completionCategory(category)
                .earnedCredits(status == CompletionStatus.COMPLETED ? credits : null)
                .gradeValue(req.grade() == null ? null : req.grade().trim().toUpperCase())
                .completionStatus(status)
                .attemptNo(previous.size() + 1)
                .createdAt(LocalDateTime.now(clock))
                .build());
        return CourseCompletionResponse.of(saved, creditsOf(saved, curriculumCredits()));
    }

    @Transactional
    public void delete(Long userId, Long completionId) {
        CourseCompletion c = completionRepository.findById(completionId)
                .orElseThrow(() -> ApiException.notFound("COMPLETION_NOT_FOUND", "이수 과목을 찾을 수 없어요"));
        if (!c.getUserId().equals(userId)) {
            throw ApiException.forbidden("내가 추가한 과목만 지울 수 있어요");
        }
        blockRepository.unlinkCourseCompletion(completionId);
        completionRepository.delete(c);
    }

    /** 취득 학점이 비어 있으면(수강 중) 교육과정 학점, 그것도 없으면 3학점으로 본다 */
    public static double creditsOf(CourseCompletion c, Map<String, Double> curriculumCredits) {
        if (c.getEarnedCredits() != null) {
            return c.credits();
        }
        String code = c.getMatchCode();
        return code == null || code.isBlank() ? DEFAULT_CREDITS : curriculumCredits.getOrDefault(code, DEFAULT_CREDITS);
    }

    /** 과목코드 → 교육과정 학점 */
    public Map<String, Double> curriculumCredits() {
        long ttl = curriculumCacheTtlMs;

        if (ttl <= 0) {
            return loadCurriculumCredits();
        }

        CreditSnapshot snapshot = creditSnapshot;

        if (!isFresh(snapshot, clock.millis(), ttl)) {
            synchronized (this) {
                snapshot = creditSnapshot;

                if (!isFresh(snapshot, clock.millis(), ttl)) {
                    snapshot = new CreditSnapshot(
                            java.util.Collections.unmodifiableMap(loadCurriculumCredits()),
                            clock.millis());
                    creditSnapshot = snapshot;
                }
            }
        }

        return new HashMap<>(snapshot.credits());
    }

    @org.springframework.beans.factory.annotation.Value("${boogilog.curriculum-cache-ttl-ms:0}")
    private long curriculumCacheTtlMs;

    private volatile CreditSnapshot creditSnapshot;

    private record CreditSnapshot(
            Map<String, Double> credits,
            long loadedAt) {
    }

    private boolean isFresh(CreditSnapshot snapshot, long now, long ttl) {
        return snapshot != null
                && now >= snapshot.loadedAt()
                && now - snapshot.loadedAt() < ttl;
    }

    private Map<String, Double> loadCurriculumCredits() {
        Map<String, Double> map = new HashMap<>();
        for (CurriculumCourse c : curriculumRepository.findAll()) {
            map.putIfAbsent(c.getCourseCode(), c.getCredits().doubleValue());
        }
        return map;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }
}
