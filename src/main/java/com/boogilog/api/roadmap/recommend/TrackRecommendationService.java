package com.boogilog.api.roadmap.recommend;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.TrackScorer.GradedCourse;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationRequest;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Item;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 1학년 트랙 추천. 후보는 교육과정 데이터가 들어 있는 트랙만. */
@Service
@RequiredArgsConstructor
public class TrackRecommendationService {

    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final CourseCompletionRepository completionRepository;
    private final CourseCompletionService completionService;

    @Transactional(readOnly = true)
    public TrackRecommendationResponse recommend(Long userId, TrackRecommendationRequest req) {
        if (req.admissionUnitId() != null && !unitRepository.existsById(req.admissionUnitId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "입학 학과를 찾을 수 없어요");
        }
        List<TrackCurriculum> candidates = candidates();

        List<GradedCourse> graded = gradedCourses(userId, req);
        List<Item> byGrades = TrackScorer.byGrades(graded, candidates);
        List<Item> byCareer = TrackScorer.byCareer(req.careerCategory(), req.interests(),
                req.assessment() == null ? null : req.assessment().topJobs(), candidates, TrackProfile.DEFAULTS);

        // 선배 추천(seniors)은 이슈 #3 에서 공개 설정(FORK/HOMEPAGE)과 함께 채운다
        return new TrackRecommendationResponse(byGrades, byCareer, TrackScorer.combine(byGrades, byCareer), List.of());
    }

    private List<TrackCurriculum> candidates() {
        Map<String, List<CurriculumCourse>> byUnit = curriculumRepository
                .findByAcademicUnitIdIn(curriculumRepository.findUnitIdsWithCurriculum()).stream()
                .collect(Collectors.groupingBy(CurriculumCourse::getAcademicUnitId));
        List<TrackCurriculum> result = new ArrayList<>();
        byUnit.keySet().stream().sorted().forEach(unitId -> {
            String name = unitRepository.findById(unitId).map(AcademicUnit::getDisplayName).orElse(unitId);
            result.add(TrackCurriculum.of(unitId, name, byUnit.get(unitId)));
        });
        return result;
    }

    /** 요청에 성적을 넣었으면 그것을, 아니면 저장된 내 이수 내역(재수강은 마지막 것)을 쓴다 */
    private List<GradedCourse> gradedCourses(Long userId, TrackRecommendationRequest req) {
        Map<String, Double> credits = completionService.curriculumCredits();
        if (req.grades() != null && !req.grades().isEmpty()) {
            Map<String, String> names = curriculumRepository.findAll().stream()
                    .collect(Collectors.toMap(CurriculumCourse::getCourseCode,
                            CurriculumCourse::getReportedCourseName, (a, b) -> a));
            return req.grades().stream()
                    .filter(g -> g.courseCode() != null && g.grade() != null)
                    .map(g -> {
                        String code = g.courseCode().trim().toUpperCase();
                        return new GradedCourse(code, names.getOrDefault(code, code), g.grade().trim().toUpperCase(),
                                credits.getOrDefault(code, CourseCompletionService.DEFAULT_CREDITS));
                    })
                    .toList();
        }
        if (userId == null) {
            return List.of();
        }
        List<CourseCompletion> latest = CreditAnalyzer.latestCompleted(
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId));
        return latest.stream()
                .map(c -> new GradedCourse(c.getMatchCode(), c.getCourseNameSnapshot(), c.getGradeValue(),
                        CourseCompletionService.creditsOf(c, credits)))
                .toList();
    }
}
