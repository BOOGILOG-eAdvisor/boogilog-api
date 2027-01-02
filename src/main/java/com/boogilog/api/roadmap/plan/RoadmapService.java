package com.boogilog.api.roadmap.plan;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.gened.GeneralEducationCatalog;
import com.boogilog.api.roadmap.gened.GeneralEducationService;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.fork.ForkChangeRepository;
import com.boogilog.api.roadmap.fork.RoadmapForkRepository;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.graduation.TrackCurriculumLoader;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.Plan;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.PlannedBlock;
import com.boogilog.api.roadmap.plan.dto.BlockCreateRequest;
import com.boogilog.api.roadmap.plan.dto.BlockUpdateRequest;
import com.boogilog.api.roadmap.plan.dto.RoadmapCreateRequest;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import com.boogilog.api.roadmap.plan.dto.RoadmapSummaryResponse;
import com.boogilog.api.roadmap.plan.dto.RoadmapUpdateRequest;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CourseCatalogRepository;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.DataStatus;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import com.boogilog.api.roadmap.school.GraduationRequirementRepository;
import com.boogilog.api.roadmap.senior.SeniorCourses;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로드맵 만들기·보기·고치기. 남의 로드맵은 못 보고 못 고친다 (선배 로드맵 보기는 senior, Fork 는 fork 패키지). */
@Service
@RequiredArgsConstructor
public class RoadmapService {

    private final RoadmapRepository roadmapRepository;
    private final RoadmapBlockRepository blockRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final AcademicUnitRepository unitRepository;
    private final CourseCatalogRepository catalogRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final GraduationRequirementRepository requirementRepository;
    private final CourseCompletionRepository completionRepository;
    private final CourseCompletionService completionService;
    private final TrackCurriculumLoader trackLoader;
    private final RoadmapForkRepository forkRepository;
    private final ForkChangeRepository forkChangeRepository;
    private final SeniorCourses seniorCourses;
    private final Clock clock;
    private final GeneralEducationService generalEducationService;
    private final GeneralEducationCatalog generalEducationCatalog;

    // ───────────────────────── 로드맵 ─────────────────────────

    @Transactional(readOnly = true)
    public List<RoadmapSummaryResponse> list(Long userId) {
        return roadmapRepository.findByUserIdOrderByIdAsc(userId).stream().map(r -> {
            List<RoadmapBlock> blocks = blocksOf(r.getId());
            double credits = blocks.stream().mapToDouble(RoadmapBlock::credits).sum();
            return new RoadmapSummaryResponse(r.getId(), r.getTitle(), r.isPrimary(), r.getPostgradPlan(), credits,
                    blocks.size(), r.getUpdatedAt());
        }).toList();
    }

    @Transactional
    public RoadmapResponse create(Long userId, RoadmapCreateRequest req) {
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND",
                        "학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        List<String> trackIds = trackIds(userId, req);
        boolean recommended = req.mode() != RoadmapCreateRequest.Mode.EMPTY;
        if (recommended && trackIds.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "자동으로 채우려면 1트랙을 먼저 골라 주세요");
        }
        List<TrackCurriculum> tracks = trackLoader.load(trackIds);
        String completionType = trackLoader.completionType(trackIds);
        GraduationRuleSet rules = GraduationRuleSet.from(requirementRepository.findAll(),
                profile.getAdmissionYear(), profile.getAdmissionUnitId(), completionType);

        Plan plan = InitialRoadmapPlanner.plan(profile.getAdmissionYear(), Term.of(LocalDate.now(clock)), tracks,
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId), rules,
                completionService.curriculumCredits(), recommended, req.creditsPerSemester(),
                recommended ? seniorCourses.load(profile, trackIds) : Map.of(),
                recommended ? generalEducationService.blanks(userId) : null);

        Roadmap roadmap = save(userId, req.title().trim(), req.postgradPlan(), plan.blocks());
        return toResponse(roadmap, plan.warnings(), trackIds);
    }

    /** 계획한 블록으로 새 로드맵을 저장한다. 첫 로드맵이면 대표가 된다 (자동 생성·Fork 공용) */
    @Transactional
    public Roadmap save(Long userId, String title, String postgradPlan, List<PlannedBlock> blocks) {
        LocalDateTime now = LocalDateTime.now(clock);
        boolean first = roadmapRepository.findByUserIdOrderByIdAsc(userId).isEmpty();
        Roadmap roadmap = roadmapRepository.save(new Roadmap(userId, title, first, postgradPlan, now));

        Map<String, Integer> order = new HashMap<>();
        for (PlannedBlock b : blocks) {
            int sort = order.merge(b.year() + "-" + b.semester(), 1, Integer::sum);
            blockRepository.save(RoadmapBlock.builder()
                    .roadmapId(roadmap.getId()).blockType(b.blockType()).courseCode(b.courseCode())
                    .courseCompletionId(b.courseCompletionId()).targetYear(b.year()).targetSemester(b.semester())
                    .sortOrder(sort).title(b.title()).plannedCredits(BigDecimal.valueOf(b.credits()))
                    .status(b.status()).note(b.note()).recommendationReason(b.reason())
                    .programId(b.programId())
                    .plannedPoints(b.points() == null ? null : BigDecimal.valueOf(b.points()))
                    .build());
        }
        return roadmap;
    }

    /** 로드맵 내용 (주인 확인 없이). 남에게 보여 줄 때는 부르는 쪽에서 공개 설정을 먼저 확인해야 한다 */
    @Transactional(readOnly = true)
    public RoadmapResponse view(Roadmap roadmap) {
        return toResponse(roadmap, List.of(), myTrackIds(roadmap.getUserId()));
    }

    @Transactional(readOnly = true)
    public RoadmapResponse detail(Long userId, Long roadmapId) {
        Roadmap r = owned(userId, roadmapId);
        return toResponse(r, List.of(), myTrackIds(userId));
    }

    @Transactional
    public RoadmapResponse update(Long userId, Long roadmapId, RoadmapUpdateRequest req) {
        Roadmap r = owned(userId, roadmapId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (req.title() != null) {
            if (req.title().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "로드맵 이름을 적어 주세요");
            }
            r.rename(req.title().trim(), now);
        }
        if (req.postgradPlan() != null) {
            r.changePostgradPlan(req.postgradPlan(), now);
        }
        if (Boolean.TRUE.equals(req.isPrimary())) {
            // 대표 로드맵은 한 사람당 하나
            roadmapRepository.findByUserIdOrderByIdAsc(userId).stream()
                    .filter(other -> !other.getId().equals(r.getId()) && other.isPrimary())
                    .forEach(other -> other.markPrimary(false, now));
            r.markPrimary(true, now);
        } else if (Boolean.FALSE.equals(req.isPrimary())) {
            r.markPrimary(false, now);
        }
        return toResponse(r, List.of(), myTrackIds(userId));
    }

    @Transactional
    public void delete(Long userId, Long roadmapId) {
        Roadmap r = owned(userId, roadmapId);
        // Fork 로 만든 로드맵이면 비교 기록도 같이 지운다
        forkRepository.findByTargetRoadmapId(r.getId()).ifPresent(f -> {
            forkChangeRepository.deleteByForkId(f.getId());
            forkRepository.delete(f);
        });
        blockRepository.deleteByRoadmapId(r.getId());
        roadmapRepository.delete(r);
    }

    // ───────────────────────── 블록 ─────────────────────────

    @Transactional
    public RoadmapResponse addBlock(Long userId, Long roadmapId, BlockCreateRequest req) {
        Roadmap r = owned(userId, roadmapId);
        String code = req.courseCode() == null ? null : req.courseCode().trim().toUpperCase();
        String title = req.title() == null ? null : req.title().trim();
        BigDecimal credits = req.credits();
        if (req.blockType() == BlockType.COURSE) {
            if (code == null || code.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "과목 블록은 과목코드가 필요해요");
            }
            CurriculumCourse cc = curriculumRepository.findAll().stream()
                    .filter(c -> code.equals(c.getCourseCode())).findFirst().orElse(null);
            String catalogName = catalogRepository.findById(code).map(c -> c.getCourseName()).orElse(null);
            if (title == null || title.isEmpty()) {
                title = catalogName != null ? catalogName : cc != null ? cc.getReportedCourseName() : null;
            }
            if (title == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "학교 데이터에 없는 과목이에요. 과목명을 같이 적어 주세요");
            }
            if (credits == null) {
                credits = cc != null ? cc.getCredits() : BigDecimal.valueOf(CourseCompletionService.DEFAULT_CREDITS);
            }
        } else if (title == null || title.isEmpty()) {
            title = req.blockType() == BlockType.EMPTY ? "비어 있음" : null;
            if (title == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "블록 이름을 적어 주세요");
            }
        }
        int sort = semesterBlocks(r.getId(), req.year(), req.semester()).size() + 1;
        blockRepository.save(RoadmapBlock.builder()
                .roadmapId(r.getId()).blockType(req.blockType())
                .courseCode(req.blockType() == BlockType.COURSE ? code : null)
                .programId(req.blockType() == BlockType.EXTRACURRICULAR ? req.programId() : null)
                .targetYear(req.year()).targetSemester(req.semester()).sortOrder(sort).title(title)
                .plannedCredits(credits).plannedPoints(req.points()).status(req.status()).note(req.note())
                .build());
        r.touch(LocalDateTime.now(clock));
        return toResponse(r, List.of(), myTrackIds(userId));
    }

    @Transactional
    public RoadmapResponse updateBlock(Long userId, Long blockId, BlockUpdateRequest req) {
        RoadmapBlock block = blockRepository.findById(blockId)
                .orElseThrow(() -> ApiException.notFound("BLOCK_NOT_FOUND", "블록을 찾을 수 없어요"));
        Roadmap r = owned(userId, block.getRoadmapId());
        if (req.status() != null) {
            block.changeStatus(req.status());
        }
        if (req.note() != null) {
            block.changeNote(req.note());
        }
        if (req.year() != null || req.semester() != null || req.sortOrder() != null) {
            int fromYear = block.getTargetYear();
            int fromSemester = block.getTargetSemester();
            int toYear = req.year() != null ? req.year() : fromYear;
            int toSemester = req.semester() != null ? req.semester() : fromSemester;

            List<RoadmapBlock> target = new ArrayList<>(semesterBlocks(r.getId(), toYear, toSemester));
            target.removeIf(b -> b.getId().equals(block.getId()));
            int index = req.sortOrder() == null ? target.size() : Math.min(req.sortOrder() - 1, target.size());
            target.add(index, block);
            block.moveTo(toYear, toSemester, index + 1);
            renumber(target);
            if (fromYear != toYear || fromSemester != toSemester) {
                List<RoadmapBlock> source = new ArrayList<>(semesterBlocks(r.getId(), fromYear, fromSemester));
                source.removeIf(b -> b.getId().equals(block.getId()));
                renumber(source);
            }
        }
        r.touch(LocalDateTime.now(clock));
        return toResponse(r, List.of(), myTrackIds(userId));
    }

    @Transactional
    public void deleteBlock(Long userId, Long blockId) {
        RoadmapBlock block = blockRepository.findById(blockId)
                .orElseThrow(() -> ApiException.notFound("BLOCK_NOT_FOUND", "블록을 찾을 수 없어요"));
        Roadmap r = owned(userId, block.getRoadmapId());
        blockRepository.delete(block);
        List<RoadmapBlock> rest = new ArrayList<>(
                semesterBlocks(r.getId(), block.getTargetYear(), block.getTargetSemester()));
        rest.removeIf(b -> b.getId().equals(block.getId()));
        renumber(rest);
        r.touch(LocalDateTime.now(clock));
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private Roadmap owned(Long userId, Long roadmapId) {
        Roadmap r = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> ApiException.notFound("ROADMAP_NOT_FOUND", "로드맵을 찾을 수 없어요"));
        if (!r.isOwnedBy(userId)) {
            throw ApiException.forbidden("내 로드맵만 보고 고칠 수 있어요");
        }
        return r;
    }

    private List<String> trackIds(Long userId, RoadmapCreateRequest req) {
        if (req.track1Id() == null && req.track2Id() == null) {
            return myTrackIds(userId);
        }
        List<String> ids = new ArrayList<>();
        for (String id : new String[] {req.track1Id(), req.track2Id()}) {
            if (id == null || id.isBlank()) {
                continue;
            }
            if (!unitRepository.existsById(id)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "트랙을 찾을 수 없어요: " + id);
            }
            if (ids.contains(id)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "1트랙과 2트랙은 서로 달라야 해요");
            }
            ids.add(id);
        }
        return ids;
    }

    private List<String> myTrackIds(Long userId) {
        return trackRepository.findByUserIdOrderByTrackSlot(userId).stream()
                .map(StudentTrack::getAcademicUnitId).toList();
    }

    private List<RoadmapBlock> blocksOf(Long roadmapId) {
        return blockRepository.findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(roadmapId);
    }

    private List<RoadmapBlock> semesterBlocks(Long roadmapId, int year, int semester) {
        return blockRepository.findByRoadmapIdAndTargetYearAndTargetSemesterOrderBySortOrderAsc(roadmapId, year,
                semester);
    }

    private static int rank(String category) {
        return switch (category) {
            case "전필" -> 3;
            case "전기" -> 2;
            default -> 1;
        };
    }

    private static void renumber(List<RoadmapBlock> blocks) {
        for (int i = 0; i < blocks.size(); i++) {
            blocks.get(i).changeSortOrder(i + 1);
        }
    }

    /** "웹공학트랙" + "전선" → "웹공학 전선". 트랙 과목이 아니면 이수구분만 */
    private static String trackLabel(TrackCurriculum track, String category) {
        if (track == null) {
            return category;
        }
        String name = track.name().endsWith("트랙") ? track.name().substring(0, track.name().length() - 2)
                : track.name();
        return name + " " + category;
    }

    /**
     * 블록 이수구분: 학점을 센 트랙의 교육과정 기준. 트랙 표시와 학업 현황의 트랙별 학점이 서로 맞게 한다.
     * 학점을 센 트랙을 모르면 내 트랙 중 전필 > 전기 > 전선.
     * 교육과정에 없으면 이수 기록의 구분.
     */
    private RoadmapResponse toResponse(Roadmap r, List<String> warnings, List<String> trackIds) {
        blockRepository.flush();
        Map<String, String> category = new HashMap<>();
        List<RoadmapResponse.Track> tracks = new ArrayList<>();
        Map<String, TrackCurriculum> byUnit = new HashMap<>();
        for (TrackCurriculum t : trackLoader.load(trackIds)) {
            byUnit.put(t.unitId(), t);
            tracks.add(new RoadmapResponse.Track(t.unitId(), t.name(), DataStatus.of(!t.byCode().isEmpty())));
            t.byCode().forEach((code, cc) -> category.merge(code, cc.getCompletionCategory(),
                    (a, b) -> rank(b) > rank(a) ? b : a));
        }
        Set<String> generalCodes = new java.util.HashSet<>(completionRepository.findGeneralCourseCodes());
        generalEducationCatalog.all().forEach(c -> generalCodes.add(c.code()));
        Map<Long, String> completionCategory = new HashMap<>();
        completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(r.getUserId())
                .forEach(c -> completionCategory.put(c.getId(), c.getCompletionCategory()));

        Progress progress = progress(r, trackIds);
        Map<String, String> countedTrack = progress == null ? Map.of() : progress.result().countedTrack();

        Map<String, List<RoadmapResponse.Block>> bySemester = new LinkedHashMap<>();
        Map<String, Double> credits = new HashMap<>();
        for (RoadmapBlock b : blocksOf(r.getId())) {
            String key = b.getTargetYear() + "-" + b.getTargetSemester();
            TrackCurriculum counted = b.getCourseCode() == null ? null
                    : byUnit.get(countedTrack.get(b.getCourseCode()));
            String cat = counted != null ? counted.categoryOf(b.getCourseCode())
                    : b.getCourseCode() != null ? category.get(b.getCourseCode()) : null;
            if (cat == null && b.getCourseCompletionId() != null) {
                cat = completionCategory.get(b.getCourseCompletionId());
            }
            if (cat == null && generalCodes.contains(b.getCourseCode())) {
                cat = "교양";
            }
            bySemester.computeIfAbsent(key, k -> new ArrayList<>()).add(new RoadmapResponse.Block(
                    b.getId(), b.getBlockType(), b.getCourseCode(), b.getProgramId(), b.getTitle(), cat,
                    b.getPlannedCredits() == null ? null : b.getPlannedCredits().doubleValue(),
                    b.getPlannedPoints() == null ? null : b.getPlannedPoints().doubleValue(),
                    b.getStatus(), b.getRecommendationReason(), b.getNote(), b.getSortOrder(),
                    counted == null ? null : counted.unitId(), trackLabel(counted, cat)));
            credits.merge(key, b.credits(), Double::sum);
        }
        List<RoadmapResponse.Semester> semesters = new ArrayList<>();
        List<GraduationGapChecker.Shortfall> shortfalls = shortfalls(progress);
        bySemester.forEach((key, blocks) -> {
            String[] ys = key.split("-");
            semesters.add(new RoadmapResponse.Semester(Integer.parseInt(ys[0]), Integer.parseInt(ys[1]),
                    credits.get(key), blocks));
        });
        return new RoadmapResponse(r.getId(), r.getUserId(), r.getTitle(), r.isPrimary(), r.getPostgradPlan(),
                semesters, warnings.stream().filter(Objects::nonNull).toList(), shortfalls,
                DataStatus.of(tracks.stream().allMatch(t -> t.dataStatus() == DataStatus.SUPPORTED)), tracks);
    }

    /** 들은 과목 + 듣는 중 + 이 로드맵에 계획한 과목을 다 들으면 졸업요건에서 뭐가 모자라나 */
    public List<GraduationGapChecker.Shortfall> shortfalls(Roadmap r) {
        return shortfalls(r, myTrackIds(r.getUserId()));
    }

    /** 내 로드맵인지 확인하고 돌려준다 (검사 API 등에서 사용) */
    public Roadmap ownedRoadmap(Long userId, Long roadmapId) {
        return owned(userId, roadmapId);
    }

    private List<GraduationGapChecker.Shortfall> shortfalls(Roadmap r, List<String> trackIds) {
        return shortfalls(progress(r, trackIds));
    }

    private static List<GraduationGapChecker.Shortfall> shortfalls(Progress p) {
        return p == null ? List.of()
                : GraduationGapChecker.check(p.result(), p.generalBlank(), p.freeBlank() + p.noCode(), p.rules());
    }

    /**
     * 이 로드맵의 과목을 다 들었을 때의 학점. 빈칸은 아직 과목이 아니라서 result 에 없다.
     * generalBlank = "교양 선택" 빈칸, freeBlank = 다른 빈칸, noCode = 과목코드가 없는 과목 (학점)
     */
    public record Progress(CreditAnalyzer.Result result, double generalBlank, double freeBlank, double noCode,
                           GraduationRuleSet rules) {
    }

    /** 학적 정보가 없으면 null */
    public Progress progress(Roadmap r) {
        return progress(r, myTrackIds(r.getUserId()));
    }

    private Progress progress(Roadmap r, List<String> trackIds) {
        StudentProfile profile = profileRepository.findById(r.getUserId()).orElse(null);
        if (profile == null) {
            return null;
        }
        List<TrackCurriculum> tracks = trackLoader.load(trackIds);
        GraduationRuleSet rules = GraduationRuleSet.from(requirementRepository.findAll(), profile.getAdmissionYear(),
                profile.getAdmissionUnitId(), trackLoader.completionType(trackIds));
        List<GraduationGapChecker.PlannedCourse> planned = new ArrayList<>();
        double extraGeneral = 0;
        double freeBlank = 0;
        double noCode = 0;
        Set<String> generalCodes = new java.util.HashSet<>(completionRepository.findGeneralCourseCodes());
        generalEducationCatalog.all().forEach(c -> generalCodes.add(c.code()));
        for (RoadmapBlock b : blocksOf(r.getId())) {
            if (b.getStatus() != BlockStatus.PLANNED) {
                continue; // 들었거나 듣는 중인 과목은 이수 내역으로 센다
            }
            if (b.getBlockType() == BlockType.COURSE && b.getCourseCode() != null) {
                planned.add(new GraduationGapChecker.PlannedCourse(b.getCourseCode(), b.getTitle(), b.credits(),
                        generalCodes.contains(b.getCourseCode())));
            } else if (b.getBlockType() == BlockType.EMPTY && GeneralEducationService.isGeneralBlank(b.getTitle())) {
                extraGeneral += b.credits();
            } else if (b.getBlockType() == BlockType.EMPTY) {
                freeBlank += b.credits();
            } else if (b.getBlockType() == BlockType.COURSE) {
                // 과목코드가 없는 과목은 어느 트랙인지 알 수 없어서 졸업학점에만 센다
                noCode += b.credits();
            }
        }
        Map<String, Double> lookup = completionService.curriculumCredits();
        var all = GraduationGapChecker.assumeCompleted(
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(r.getUserId()), planned, lookup);
        return new Progress(CreditAnalyzer.analyze(all, tracks, rules, lookup), extraGeneral, freeBlank, noCode, rules);
    }
}
