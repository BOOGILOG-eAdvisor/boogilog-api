package com.boogilog.api.roadmap.fork;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.completion.ProgramCompletionRepository;
import com.boogilog.api.roadmap.fork.ForkPlanner.Change;
import com.boogilog.api.roadmap.fork.ForkPlanner.Spot;
import com.boogilog.api.roadmap.fork.dto.ForkDetailResponse;
import com.boogilog.api.roadmap.fork.dto.ForkRequest;
import com.boogilog.api.roadmap.fork.dto.ForkResponse;
import com.boogilog.api.roadmap.graduation.ExtracurricularCalculator;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.RequirementKey;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.graduation.TrackCurriculumLoader;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner;
import com.boogilog.api.roadmap.plan.Roadmap;
import com.boogilog.api.roadmap.plan.RoadmapRepository;
import com.boogilog.api.roadmap.plan.RoadmapService;
import com.boogilog.api.roadmap.school.CourseRules;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import com.boogilog.api.roadmap.school.GraduationRequirementRepository;
import com.boogilog.api.roadmap.senior.SeniorService;
import com.boogilog.api.roadmap.senior.dto.SeniorRoadmapResponse;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** 선배 로드맵 Fork 와 비교. 재배치 규칙은 ForkPlanner 에 있다 */
@Service
@RequiredArgsConstructor
public class ForkService {

    private static final int MAX_TITLE = 120;

    private final SeniorService seniorService;
    private final RoadmapService roadmapService;
    private final RoadmapRepository roadmapRepository;
    private final RoadmapForkRepository forkRepository;
    private final ForkChangeRepository changeRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final CourseCompletionRepository completionRepository;
    private final CourseCompletionService completionService;
    private final ProgramCompletionRepository programRepository;
    private final GraduationRequirementRepository requirementRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final TrackCurriculumLoader trackLoader;
    private final CourseRules courseRules;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public ForkResponse fork(Long userId, Long roadmapId, ForkRequest req) {
        SeniorRoadmapResponse source = seniorService.forkable(userId, roadmapId);
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND",
                        "학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        int admissionYear = profile.getAdmissionYear();
        List<String> trackIds = trackRepository.findByUserIdOrderByTrackSlot(userId).stream()
                .map(StudentTrack::getAcademicUnitId).toList();
        List<TrackCurriculum> tracks = trackLoader.load(trackIds);
        GraduationRuleSet rules = GraduationRuleSet.from(requirementRepository.findAll(), admissionYear,
                profile.getAdmissionUnitId(), trackLoader.completionType(trackIds));
        List<CourseCompletion> completions =
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId);
        Term current = Term.of(LocalDate.now(clock));
        Term first = InitialRoadmapPlanner.firstPlannableTerm(current, completions);
        if (InitialRoadmapPlanner.slot(first.year() - admissionYear + 1, first.semester())
                >= InitialRoadmapPlanner.SLOTS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "4학년 2학기가 지나서 앞으로 채울 학기가 없어요");
        }
        double carryOver = ExtracurricularCalculator.calculate(programRepository.findByUserId(userId), current,
                rules.get(RequirementKey.EXTRA_POINTS_PER_SEMESTER)).carryOver();
        Map<String, String> codeByName = new HashMap<>();
        curriculumRepository.findAll().forEach(c -> codeByName.putIfAbsent(c.getReportedCourseName(), c.getCourseCode()));

        ForkPlanner.Result result = ForkPlanner.plan(new ForkPlanner.Input(admissionYear, current, tracks, completions,
                rules, completionService.curriculumCredits(), source.semesters(), source.displayName(), req.fromYear(),
                req.creditsPerSemester(), courseRules.load(), codeByName,
                completionRepository.findGeneralCourseCodes(), carryOver));

        Roadmap mine = roadmapService.save(userId, title(req, source), null, result.blocks());
        RoadmapFork fork = forkRepository.save(new RoadmapFork(roadmapId, mine.getId(),
                objectMapper.writeValueAsString(source), LocalDateTime.now(clock)));
        changeRepository.saveAll(result.changes().stream().map(c -> new ForkChange(fork.getId(), c.type(),
                toJson(c.before()), toJson(c.after()), c.reason())).toList());
        return new ForkResponse(fork.getId(), mine.getId(), roadmapId, result.changes(), result.warnings());
    }

    @Transactional(readOnly = true)
    public ForkDetailResponse detail(Long userId, Long forkId) {
        RoadmapFork fork = forkRepository.findById(forkId)
                .orElseThrow(() -> ApiException.notFound("FORK_NOT_FOUND", "Fork 기록을 찾을 수 없어요"));
        Roadmap mine = roadmapRepository.findById(fork.getTargetRoadmapId())
                .orElseThrow(() -> ApiException.notFound("ROADMAP_NOT_FOUND", "로드맵을 찾을 수 없어요"));
        if (!mine.isOwnedBy(userId)) {
            throw ApiException.forbidden("내가 Fork 한 것만 볼 수 있어요");
        }
        List<Change> changes = changeRepository.findByForkIdOrderByIdAsc(forkId).stream()
                .map(c -> new Change(c.getChangeType(), fromJson(c.getBeforeData()), fromJson(c.getAfterData()),
                        c.getReason())).toList();
        return new ForkDetailResponse(fork.getId(), fork.getCreatedAt(),
                objectMapper.readValue(fork.getSourceSnapshot(), SeniorRoadmapResponse.class),
                roadmapService.view(mine), changes);
    }

    private static String title(ForkRequest req, SeniorRoadmapResponse source) {
        String title = req.title() == null || req.title().isBlank()
                ? source.displayName() + " 로드맵 Fork" : req.title().trim();
        return title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title;
    }

    private String toJson(Spot spot) {
        return spot == null ? null : objectMapper.writeValueAsString(spot);
    }

    private Spot fromJson(String json) {
        return json == null ? null : objectMapper.readValue(json, Spot.class);
    }
}
