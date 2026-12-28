package com.boogilog.api.roadmap.suggest;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.graduation.TrackCurriculumLoader;
import com.boogilog.api.roadmap.plan.Roadmap;
import com.boogilog.api.roadmap.plan.RoadmapBlock;
import com.boogilog.api.roadmap.plan.RoadmapBlockRepository;
import com.boogilog.api.roadmap.plan.RoadmapService;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CourseRules;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import com.boogilog.api.roadmap.suggest.dto.CourseSuggestionResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 남은 졸업학점에 들을 과목 추천 */
@Service
@RequiredArgsConstructor
public class CourseSuggestionService {

    static final int MAX_LIMIT = 30;

    private final RoadmapService roadmapService;
    private final RoadmapBlockRepository blockRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final CourseCompletionRepository completionRepository;
    private final AcademicUnitRepository unitRepository;
    private final TrackCurriculumLoader trackLoader;
    private final CourseRules courseRules;

    @Transactional(readOnly = true)
    public CourseSuggestionResponse suggest(Long userId, Long roadmapId, String keyword, int limit) {
        Roadmap roadmap = roadmapService.ownedRoadmap(userId, roadmapId);
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND",
                        "학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        RoadmapService.Progress progress = roadmapService.progress(roadmap);
        CreditAnalyzer.Result result = progress.result();

        Set<String> have = new HashSet<>();
        completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId).stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS
                        || c.getCompletionStatus() == CompletionStatus.COMPLETED
                        && !"F".equalsIgnoreCase(c.getGradeValue()) && !"NP".equalsIgnoreCase(c.getGradeValue()))
                .forEach(c -> have.add(c.getMatchCode()));
        blockRepository.findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(roadmapId).stream()
                .map(RoadmapBlock::getCourseCode).filter(Objects::nonNull).forEach(have::add);

        Set<String> shortCore = new HashSet<>();
        for (CreditAnalyzer.TrackProgress t : result.tracks()) {
            t.details().stream().filter(b -> !"전선".equals(b.category()) && b.remaining() != null && b.remaining() > 0)
                    .forEach(b -> shortCore.add(t.unitId() + b.category()));
        }

        List<String> myIds = trackRepository.findByUserIdOrderByTrackSlot(userId).stream()
                .map(StudentTrack::getAcademicUnitId).toList();
        // 학과·전공 과목은 그 학과 학생이 듣는 것이라 다른 과목 추천에는 트랙만 쓴다
        List<TrackCurriculum> others = keyword == null || keyword.isBlank() ? List.of()
                : trackLoader.load(unitRepository.findAll().stream().filter(AcademicUnit::isTrack)
                        .map(AcademicUnit::getUnitId).filter(id -> !myIds.contains(id)).toList());

        CourseSuggester.Result found = CourseSuggester.suggest(new CourseSuggester.Input(trackLoader.load(myIds),
                others, have, shortCore, !result.missingCapstones().isEmpty(), courseRules.load(), keyword, profile.getDesiredCareer(),
                profile.getInterests()), Math.max(1, Math.min(limit, MAX_LIMIT)));

        Double total = progress.rules().get(TOTAL_CREDITS);
        Double remaining = total == null ? null : Math.max(0, total - result.earnedCredits() - progress.noCode());
        Double free = remaining == null ? null : Math.max(0, remaining - requiredElsewhere(progress));
        return new CourseSuggestionResponse(remaining, free, message(remaining, free, keyword, found),
                found.courses());
    }

    /** 남은 학점 중 교양·트랙 요건에 먼저 써야 하는 학점 */
    private static double requiredElsewhere(RoadmapService.Progress p) {
        Double general = p.rules().get(GENERAL_CREDITS);
        double generalGap = general == null ? 0 : Math.max(0, general - p.result().generalCredits());
        return generalGap + p.result().tracks().stream()
                .mapToDouble(t -> t.remaining() == null ? 0 : t.remaining()).sum();
    }

    private static String message(Double remaining, Double free, String keyword, CourseSuggester.Result found) {
        String head;
        if (remaining == null) {
            head = "졸업학점 기준이 확인 전이라 남은 학점은 계산하지 못했어요";
        } else if (remaining == 0) {
            head = "졸업학점을 다 채우는 계획이에요. 더 듣고 싶을 때 참고하세요";
        } else if (free > 0) {
            head = "졸업까지 " + fmt(remaining) + "학점 남았고, 그중 " + fmt(free) + "학점은 듣고 싶은 과목으로 채워도 돼요";
        } else {
            head = "졸업까지 " + fmt(remaining) + "학점 남았어요. 교양·트랙 요건을 먼저 채워야 해요";
        }
        if (keyword != null && !keyword.isBlank() && !found.keywordMatched()) {
            head += ". '" + keyword.trim() + "' 과목은 못 찾아서 내 트랙 과목을 추천해요";
        }
        return head;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
