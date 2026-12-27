package com.boogilog.api.roadmap.fork;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;
import static com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.SLOTS;
import static com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.semester;
import static com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.slot;
import static com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.year;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.graduation.Capstone;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker.PlannedCourse;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner.PlannedBlock;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import com.boogilog.api.roadmap.recommend.Josa;
import com.boogilog.api.roadmap.school.CourseRules;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 선배 로드맵을 내 이수 현황에 맞게 다시 짜기 (순수 로직, DB 없이 테스트 가능).
 *
 * 1. 내가 들은·듣는 중인 과목은 내 기록대로 놓는다 (InitialRoadmapPlanner 와 같음).
 * 2. 선배 로드맵에서 fromYear 학년부터 하나씩 본다.
 *    이미 들은 과목·듣는 중인 과목·두 번 나온 과목·내 트랙에 없는 전공은 뺀다(REMOVE).
 *    최근 해에 개설 기록이 없는 과목은 같은 학점의 빈칸으로 바꾼다(EMPTY). 교양은 그대로 가져온다.
 * 3. 내 트랙의 모자란 전필(기준 15학점까지)·전기, 확인된 선수과목을 더하고(ADD), 그래도 트랙 학점이 모자라면 전선을 더한다.
 * 4. 선배가 들은 학기를 먼저 시도하고, 지난 학기·개설 학기·선수과목·학점 한도에 걸리면 옮긴다(MOVE).
 *    자리는 내 전필·전기 → 선배의 다른 과목 → 더 넣는 전선 → 빈칸 순으로 준다.
 *    끝까지 자리가 없으면 필수는 4-2 에 넣고 경고, 나머지는 뺀다.
 * 5. 비교과는 학기당 200P 를 넘으면 다음 학기로 옮긴다.
 *    옮기지 않고 그대로 가져온 것은 KEEP 으로 이유와 같이 남긴다.
 * 6. 교양·졸업학점이 모자라면 "교양 선택"·"자유 선택" 빈칸을 넣는다.
 */
public final class ForkPlanner {

    private ForkPlanner() {
    }

    /** label 은 화면에 그대로 띄울 말 */
    public enum ChangeType {
        KEEP("유지"), REMOVE("삭제"), MOVE("학기 조정"), EMPTY("빈칸"), ADD("추가");

        private final String label;

        ChangeType(String label) {
            this.label = label;
        }
    }

    /** 바뀐 블록의 이름과 자리 */
    public record Spot(String title, String courseCode, Integer year, Integer semester) {
    }

    /** before = 선배 로드맵에서의 자리, after = 내 로드맵에서의 자리 */
    public record Change(ChangeType type, Spot before, Spot after, String reason) {

        @JsonProperty("typeLabel")
        public String typeLabel() {
            return type.label;
        }
    }

    /**
     * codeByName: 과목코드가 비어 있는 블록을 과목명으로 교육과정 코드에 잇는 데 쓴다.
     * generalCodes: 교양으로 확인된 과목코드. carryOverPoints: 다음 학기로 이월되는 비교과 포인트.
     */
    public record Input(int admissionYear, Term current, List<TrackCurriculum> tracks,
                        List<CourseCompletion> completions, GraduationRuleSet rules, Map<String, Double> creditLookup,
                        List<RoadmapResponse.Semester> source, String sourceName, Integer fromYear,
                        Integer wantedCredits, CourseRules.Rules courses, Map<String, String> codeByName,
                        Set<String> generalCodes, double carryOverPoints) {
    }

    public record Result(List<PlannedBlock> blocks, List<Change> changes, List<String> warnings) {
    }

    public static Result plan(Input in) {
        return new Run(in).run();
    }

    /** 자리를 잡아야 하는 과목. sourceSlot 이 null 이면 원본에 없던(더한) 과목 */
    private record Item(String code, String title, double credits, boolean general, boolean required,
                        Integer sourceSlot, int wantedSlot, String reason) {

        /** 코드가 없는 과목은 이름으로 구분한다 */
        String key() {
            return code != null ? code : title;
        }
    }

    private static final class Run {

        private final Input in;
        private final List<PlannedBlock> blocks = new ArrayList<>();
        private final List<Change> changes = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();
        private final Set<String> passed = new HashSet<>();
        private final Set<String> inProgress = new HashSet<>();
        private final Map<String, Item> pool = new HashMap<>();
        private final Map<String, Integer> placedAt = new HashMap<>();
        private final Set<String> dropped = new HashSet<>();
        private final Set<String> earlierInSource = new HashSet<>();
        private final double[] load = new double[SLOTS];
        private final double[] cap;
        private final int firstSlot;
        private final int fromYear;
        private int overflow;

        Run(Input in) {
            this.in = in;
            Term first = InitialRoadmapPlanner.firstPlannableTerm(in.current(), in.completions());
            firstSlot = Math.max(0, slot(first.year() - in.admissionYear() + 1, first.semester()));
            if (firstSlot >= SLOTS) {
                throw new IllegalArgumentException("앞으로 채울 학기가 없음");
            }
            fromYear = in.fromYear() != null ? in.fromYear() : year(firstSlot);
            cap = InitialRoadmapPlanner.semesterCaps(in.rules(), in.completions(), first, firstSlot,
                    in.wantedCredits());
        }

        Result run() {
            placeHistory();
            List<Item> fromSenior = new ArrayList<>();
            List<Item> closed = new ArrayList<>();
            readSource(fromSenior, closed);

            List<Item> core = new ArrayList<>(fromSenior.stream().filter(Item::required).toList());
            core.addAll(missingCore(fromSenior));
            List<Item> others = fromSenior.stream().filter(i -> !i.required()).toList();
            core.forEach(i -> pool.put(i.key(), i));
            others.forEach(i -> pool.put(i.key(), i));
            core.stream().sorted(Comparator.comparingInt(Item::wantedSlot)).forEach(i -> place(i, new HashSet<>()));
            others.forEach(i -> place(i, new HashSet<>()));

            addElectives();
            closed.forEach(this::placeEmpty);
            fillGaps();

            if (overflow > 0) {
                warnings.add(overflow + "과목은 학기 학점 한도 때문에 4학년 2학기에 몰아 넣었어요. 직접 옮겨 주세요");
            }
            // 한 학기 안에서는 과목·빈칸을 먼저, 비교과·학사제도를 나중에
            blocks.sort(Comparator.comparingInt(b -> b.blockType() == BlockType.COURSE
                    || b.blockType() == BlockType.EMPTY ? 0 : 1));
            changes.sort(Comparator.comparingInt(Run::order));
            return new Result(blocks, changes, warnings);
        }

        // ───────── 1. 내 기록 ─────────

        private void placeHistory() {
            blocks.addAll(InitialRoadmapPlanner.plan(in.admissionYear(), in.current(), in.tracks(), in.completions(),
                    in.rules(), in.creditLookup(), false).blocks());
            blocks.forEach(b -> load[slot(b.year(), b.semester())] += b.credits());
            for (CourseCompletion c : CreditAnalyzer.latestCompleted(in.completions())) {
                if (!"F".equalsIgnoreCase(c.getGradeValue()) && !"NP".equalsIgnoreCase(c.getGradeValue())) {
                    remember(passed, c);
                }
            }
            in.completions().stream().filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS)
                    .forEach(c -> remember(inProgress, c));
        }

        private static void remember(Set<String> set, CourseCompletion c) {
            set.add(c.getMatchCode() != null ? c.getMatchCode() : c.getCourseNameSnapshot());
        }

        // ───────── 2. 선배 로드맵 읽기 ─────────

        private void readSource(List<Item> keep, List<Item> closed) {
            boolean canJudgeTrack = !in.tracks().isEmpty()
                    && in.tracks().stream().noneMatch(t -> t.byCode().isEmpty());
            if (in.tracks().isEmpty()) {
                warnings.add("아직 트랙을 안 골라서 선배 전공 과목을 그대로 가져왔어요. 트랙을 고른 뒤 다시 Fork 하면 맞춰 드려요");
            } else if (!canJudgeTrack) {
                warnings.add("교육과정 자료가 없는 트랙이 있어서 내 트랙에 없는 과목인지는 확인하지 못했어요");
            }
            double[] points = new double[SLOTS];
            points[firstSlot] = in.carryOverPoints();
            Set<String> seen = new HashSet<>();
            int unknown = 0;

            for (RoadmapResponse.Semester s : in.source()) {
                for (RoadmapResponse.Block b : s.blocks()) {
                    int at = slot(s.year(), s.semester());
                    String code = b.courseCode() != null ? b.courseCode()
                            : b.blockType() == BlockType.COURSE ? in.codeByName().get(b.title()) : null;
                    String key = code != null ? code : b.title();
                    if (s.year() < fromYear) {
                        if (b.blockType() == BlockType.COURSE) {
                            earlierInSource.add(key);
                        }
                        continue;
                    }
                    Spot before = new Spot(b.title(), code, s.year(), s.semester());
                    switch (b.blockType()) {
                        case EMPTY -> remove(before, "선배의 빈칸이라 가져오지 않았어요");
                        case EXTRACURRICULAR -> placeProgram(b, before, at, points);
                        case ACADEMIC_SYSTEM -> placeSystem(b, before, at);
                        case COURSE -> {
                            boolean general = b.category() != null && b.category().startsWith("교")
                                    || code != null && in.generalCodes().contains(code);
                            boolean mine = in.tracks().stream().anyMatch(t -> t.contains(code));
                            if (passed.contains(key)) {
                                remove(before, "이미 이수한 과목");
                            } else if (inProgress.contains(key)) {
                                remove(before, "지금 듣고 있는 과목");
                            } else if (!seen.add(key)) {
                                remove(before, "원본에 두 번 있는 과목");
                            } else if (canJudgeTrack && !mine && !general) {
                                remove(before, "내 트랙(" + in.tracks().stream().map(TrackCurriculum::name)
                                        .collect(Collectors.joining("·")) + ") 교육과정에 없는 과목");
                            } else {
                                double credits = b.credits() != null ? b.credits()
                                        : in.creditLookup().getOrDefault(code, InitialRoadmapPlanner.EMPTY_BLOCK_CREDITS);
                                Item item = new Item(code, b.title(), credits, general, isRequired(code), at, at,
                                        in.sourceName() + " 로드맵");
                                if (in.courses().notOffered(code) && !neededCapstone(code)) {
                                    dropped.add(key);
                                    closed.add(item);
                                } else {
                                    keep.add(item);
                                    unknown += in.courses().offeredSemesters(code).isEmpty() ? 1 : 0;
                                }
                            }
                        }
                    }
                }
            }
            if (unknown > 0) {
                warnings.add("교양 등 " + unknown + "과목은 개설 자료가 없어서 지금 열리는지 확인하지 못했어요");
            }
        }

        /** 캡스톤디자인은 졸업 필수라 개설 기록이 없어도 빈칸으로 바꾸지 않는다 */
        private boolean neededCapstone(String code) {
            return in.rules().capstoneRequired() && in.tracks().stream()
                    .anyMatch(t -> t.contains(code) && Capstone.isCapstone(t.byCode().get(code)));
        }

        private boolean isRequired(String code) {
            return code != null && in.tracks().stream()
                    .anyMatch(t -> t.contains(code) && "전필".equals(t.categoryOf(code)));
        }

        /** 비교과: 학기당 인정 한도를 넘으면 뒤 학기로 */
        private void placeProgram(RoadmapResponse.Block b, Spot before, int at, double[] points) {
            double p = b.points() == null ? 0 : b.points();
            Double limit = in.rules().get(EXTRA_POINTS_PER_SEMESTER);
            int start = Math.max(firstSlot, at);
            int to = IntStream.range(start, SLOTS).filter(s -> limit == null || p == 0 || points[s] + p <= limit)
                    .findFirst().orElse(-1);
            if (to < 0) {
                remove(before, "학기당 비교과 " + fmt(limit) + "P 한도를 넘어서 넣을 학기가 없어요");
                return;
            }
            points[to] += p;
            blocks.add(new PlannedBlock(year(to), semester(to), BlockType.EXTRACURRICULAR, null, null, b.title(), 0,
                    BlockStatus.PLANNED, in.sourceName() + " 로드맵", null, b.programId(), b.points()));
            if (to != at) {
                changes.add(new Change(ChangeType.MOVE, before, spot(b.title(), null, to), at < firstSlot && to == start
                        ? "이미 지난 학기라 옮겼어요" : "학기당 비교과 " + fmt(limit) + "P 한도 때문에 옮겼어요"));
            } else {
                keep(before, "비교과라 선배와 같은 학기에 뒀어요");
            }
        }

        private void placeSystem(RoadmapResponse.Block b, Spot before, int at) {
            int to = Math.max(firstSlot, at);
            blocks.add(new PlannedBlock(year(to), semester(to), BlockType.ACADEMIC_SYSTEM, null, null, b.title(), 0,
                    BlockStatus.PLANNED, in.sourceName() + " 로드맵", "선배 개인 계획이에요. 나에게 맞는지 확인해 주세요"));
            if (to != at) {
                changes.add(new Change(ChangeType.MOVE, before, spot(b.title(), null, to), "이미 지난 학기라 옮겼어요"));
            } else {
                keep(before, "선배 개인 계획이라 확인이 필요해요");
            }
        }

        // ───────── 3. 내 트랙에서 모자란 과목 ─────────

        private List<Item> missingCore(List<Item> fromSenior) {
            Set<String> have = new HashSet<>(passed);
            have.addAll(inProgress);
            have.addAll(dropped);
            fromSenior.forEach(i -> have.add(i.key()));
            List<Item> result = new ArrayList<>();
            CreditAnalyzer.Result before = analyze(fromSenior);
            for (int i = 0; i < in.tracks().size(); i++) {
                TrackCurriculum t = in.tracks().get(i);
                for (CurriculumCourse cc : InitialRoadmapPlanner.pickRequired(t, in.tracks(), have,
                        before.tracks().get(i).remainingOf("전필"), in.rules(), firstSlot, in.courses()::notOffered,
                        code -> 0)) {
                    have.add(cc.getCourseCode());
                    result.add(added(cc, true, t.name() + (earlierInSource.contains(cc.getCourseCode())
                            ? " 전필인데 선배는 더 일찍 들었고 나는 아직 안 들음" : " 전필인데 원본에 없음")));
                }
            }
            List<Item> all = new ArrayList<>(fromSenior);
            all.addAll(result);
            CreditAnalyzer.Result progress = analyze(all);
            for (int i = 0; i < in.tracks().size(); i++) {
                TrackCurriculum t = in.tracks().get(i);
                double gap = bucketRemaining(progress.tracks().get(i), "전기");
                for (CurriculumCourse cc : t.byCode().values()) {
                    if (gap > 0 && "전기".equals(cc.getCompletionCategory()) && have.add(cc.getCourseCode())) {
                        result.add(added(cc, true, t.name() + " 전기 학점이 모자라서 넣었어요"));
                        gap -= cc.getCredits().doubleValue();
                    }
                }
            }
            return result;
        }

        /** 트랙 학점이 찰 때까지 전선을 하나씩 넣는다 (최근 해에 열린 과목만, 권장 학기가 안 지난 것부터) */
        private void addElectives() {
            for (int i = 0; i < in.tracks().size(); i++) {
                TrackCurriculum t = in.tracks().get(i);
                List<CurriculumCourse> options = t.byCode().values().stream()
                        .filter(cc -> InitialRoadmapPlanner.countsAsElective(cc, in.rules()))
                        .filter(cc -> !in.courses().notOffered(cc.getCourseCode()))
                        .filter(cc -> !taken(cc.getCourseCode()) && !pool.containsKey(cc.getCourseCode()))
                        .sorted(Comparator.comparingInt((CurriculumCourse cc) ->
                                        "전선".equals(cc.getCompletionCategory()) ? 0 : 1)
                                .thenComparingInt(cc -> InitialRoadmapPlanner.recommendedSlot(cc) < firstSlot ? 1 : 0)
                                .thenComparingInt(InitialRoadmapPlanner::recommendedSlot))
                        .toList();
                for (CurriculumCourse cc : options) {
                    CreditAnalyzer.TrackProgress p = analyze(placedItems()).tracks().get(i);
                    boolean enough = (p.required() == null || p.earned() >= p.required())
                            && bucketRemaining(p, "전선") <= 0;
                    if (enough) {
                        break;
                    }
                    Item item = added(cc, false, t.name() + " 학점이 모자라서 넣은 " + cc.getCompletionCategory());
                    pool.put(item.key(), item);
                    place(item, new HashSet<>());
                }
            }
        }

        private Item added(CurriculumCourse cc, boolean required, String reason) {
            return new Item(cc.getCourseCode(), cc.getReportedCourseName(), cc.getCredits().doubleValue(), false,
                    required, null, Math.max(firstSlot, InitialRoadmapPlanner.recommendedSlot(cc)), reason);
        }

        // ───────── 4. 학기 정하기 ─────────

        /** 선수과목을 먼저 놓고 그다음 이 과목을 놓는다. visiting = 선수과목이 서로 물려 있을 때 멈추기 위한 표시 */
        private void place(Item item, Set<String> visiting) {
            if (placedAt.containsKey(item.key()) || dropped.contains(item.key()) || !visiting.add(item.key())) {
                return;
            }
            int min = firstSlot;
            String after = null;
            for (String pre : in.courses().prerequisites().getOrDefault(item.key(), List.of())) {
                if (taken(pre)) {
                    continue;
                }
                Item preItem = pool.get(pre);
                if (preItem == null && !dropped.contains(pre) && !in.courses().notOffered(pre)) {
                    String name = in.courses().names().getOrDefault(pre, pre);
                    preItem = new Item(pre, name, in.creditLookup().getOrDefault(pre,
                            InitialRoadmapPlanner.EMPTY_BLOCK_CREDITS), in.generalCodes().contains(pre),
                            item.required(), null, Math.max(firstSlot, item.wantedSlot() - 1),
                            "'" + item.title() + "' 선수과목");
                    pool.put(pre, preItem);
                }
                if (preItem != null) {
                    place(preItem, visiting);
                }
                Integer preSlot = placedAt.get(pre);
                if (preSlot == null) {
                    warnings.add("'" + item.title() + "' 선수과목 '" + in.courses().names().getOrDefault(pre, pre)
                            + "'을(를) 로드맵에 넣지 못했어요. 확인해 주세요");
                } else if (preSlot + 1 > min) {
                    min = preSlot + 1;
                    after = preItem.title();
                }
            }

            Set<Integer> offered = in.courses().offeredSemesters(item.code());
            int to = findSlot(item, min, offered);
            String note = null;
            if (to < 0 && item.required()) {
                to = findSlot(item, min, Set.of());
                if (to < 0) {
                    to = SLOTS - 1;
                    overflow++;
                    note = "학기 학점 한도를 넘어요. 다른 학기로 옮겨 주세요";
                }
            }
            if (to < 0) {
                dropped.add(item.key());
                if (item.sourceSlot() != null) {
                    remove(sourceSpot(item), "학기 학점 한도를 지키면 넣을 수 있는 학기가 없어요");
                }
                return;
            }
            placedAt.put(item.key(), to);
            load[to] += item.credits();
            String moved = item.sourceSlot() == null || item.sourceSlot() == to ? null
                    : moveReason(item, min, after, offered);
            blocks.add(new PlannedBlock(year(to), semester(to), BlockType.COURSE, item.code(), null, item.title(),
                    item.credits(), BlockStatus.PLANNED, item.reason(), note != null ? note : moved));
            Spot spot = spot(item.title(), item.code(), to);
            if (item.sourceSlot() == null) {
                changes.add(new Change(ChangeType.ADD, null, spot, item.reason()));
            } else if (moved != null) {
                changes.add(new Change(ChangeType.MOVE, sourceSpot(item), spot, moved));
            } else {
                keep(spot, keepReason(item));
            }
        }

        /** 원하는 학기 → 뒤쪽 같은 학기(1·2) → 뒤쪽 아무 학기 → 앞쪽 순으로 자리를 찾는다. 없으면 -1 */
        private int findSlot(Item item, int min, Set<Integer> offered) {
            int wanted = item.wantedSlot();
            return IntStream.range(min, SLOTS).boxed()
                    .filter(s -> offered.isEmpty() || offered.contains(semester(s)))
                    .filter(s -> load[s] + item.credits() <= cap[s])
                    .min(Comparator.comparingInt((Integer s) -> s < wanted ? 1 : 0)
                            .thenComparingInt(s -> semester(s) == semester(wanted) ? 0 : 1)
                            .thenComparingInt(s -> Math.abs(s - wanted)))
                    .orElse(-1);
        }

        private String moveReason(Item item, int min, String after, Set<Integer> offered) {
            if (item.sourceSlot() < firstSlot) {
                return "이미 지난 학기라 옮겼어요";
            }
            if (!offered.isEmpty() && !offered.contains(semester(item.sourceSlot()))) {
                return in.courses().offeringYear() + "년엔 " + offered.iterator().next() + "학기에만 열려서 옮겼어요";
            }
            if (item.sourceSlot() < min) {
                return "선수과목 '" + after + "' 다음 학기로 옮겼어요";
            }
            return "학기 학점 한도(" + fmt(cap[item.sourceSlot()]) + "학점) 때문에 옮겼어요";
        }

        private void placeEmpty(Item item) {
            String why = in.courses().offeringYear() + "년 개설 기록이 없는 과목";
            int to = findSlot(item, firstSlot, Set.of());
            if (to < 0) {
                remove(sourceSpot(item), why + "이고 학점이 꽉 차서 빈칸도 넣지 않았어요");
                return;
            }
            load[to] += item.credits();
            blocks.add(new PlannedBlock(year(to), semester(to), BlockType.EMPTY, null, null, "비어 있음", item.credits(),
                    BlockStatus.PLANNED, in.sourceName() + " 로드맵",
                    "'" + item.title() + "'은(는) " + why + "이라 비워 뒀어요. 다른 과목을 골라 채우세요"));
            changes.add(new Change(ChangeType.EMPTY, sourceSpot(item), spot("비어 있음", null, to),
                    why + "이라 비워 뒀어요"));
        }

        // ───────── 6. 교양·자유 선택 빈칸 ─────────

        private void fillGaps() {
            CreditAnalyzer.Result r = analyze(placedItems());
            double empty = blocks.stream().filter(b -> b.blockType() == BlockType.EMPTY)
                    .mapToDouble(PlannedBlock::credits).sum();
            double general = gap(in.rules().get(GENERAL_CREDITS), r.generalCredits());
            int generalBlocks = (int) Math.ceil(general / InitialRoadmapPlanner.EMPTY_BLOCK_CREDITS);
            double free = gap(in.rules().get(TOTAL_CREDITS), r.earnedCredits() + empty
                    + generalBlocks * InitialRoadmapPlanner.EMPTY_BLOCK_CREDITS);
            int from = blocks.size();
            InitialRoadmapPlanner.fillEmpty(blocks, load, firstSlot, cap, generalBlocks, "교양 선택",
                    "교양 " + fmt(general) + "학점 더 필요");
            InitialRoadmapPlanner.fillEmpty(blocks, load, firstSlot, cap,
                    (int) Math.ceil(free / InitialRoadmapPlanner.EMPTY_BLOCK_CREDITS), "자유 선택",
                    "졸업학점까지 " + fmt(free) + "학점 더 필요 (교양·전공 아무거나)");
            for (PlannedBlock b : blocks.subList(from, blocks.size())) {
                changes.add(new Change(ChangeType.ADD, null, new Spot(b.title(), null, b.year(), b.semester()),
                        b.reason()));
            }
        }

        // ───────── 도우미 ─────────

        private boolean taken(String code) {
            return passed.contains(code) || inProgress.contains(code);
        }

        private List<Item> placedItems() {
            return pool.values().stream().filter(i -> placedAt.containsKey(i.key())).toList();
        }

        private CreditAnalyzer.Result analyze(List<Item> planned) {
            return CreditAnalyzer.analyze(GraduationGapChecker.assumeCompleted(in.completions(), planned.stream()
                            .map(i -> new PlannedCourse(i.key(), i.title(), i.credits(), i.general())).toList(),
                    in.creditLookup()), in.tracks(), in.rules(), in.creditLookup());
        }

        private static double bucketRemaining(CreditAnalyzer.TrackProgress p, String category) {
            return p.details().stream().filter(b -> b.category().equals(category) && b.remaining() != null)
                    .mapToDouble(CreditAnalyzer.Bucket::remaining).sum();
        }

        private void keep(Spot at, String reason) {
            changes.add(new Change(ChangeType.KEEP, at, at, reason));
        }

        private String keepReason(Item item) {
            if (item.general()) {
                return "교양이라 그대로 가져왔어요";
            }
            return in.tracks().stream().filter(t -> t.contains(item.code()))
                    .min(Comparator.comparingInt(t -> "전필".equals(t.categoryOf(item.code())) ? 0 : 1))
                    .map(t -> t.name() + " " + Josa.attach(t.categoryOf(item.code()), "이라", "라") + " 그대로 뒀어요")
                    .orElse("선배와 같은 학기에 뒀어요");
        }

        private void remove(Spot before, String reason) {
            changes.add(new Change(ChangeType.REMOVE, before, null, reason));
        }

        private static Spot sourceSpot(Item item) {
            return spot(item.title(), item.code(), item.sourceSlot());
        }

        private static Spot spot(String title, String code, int slot) {
            return new Spot(title, code, year(slot), semester(slot));
        }

        /** 학기 순 (원본 자리가 있으면 원본, 없으면 새 자리) */
        private static int order(Change c) {
            Spot s = c.before() != null ? c.before() : c.after();
            return slot(s.year(), s.semester());
        }

        private static double gap(Double required, double have) {
            return required == null ? 0 : Math.max(0, required - have);
        }

        private static String fmt(double v) {
            return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
        }
    }
}
