package com.boogilog.api.roadmap.senior;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.plan.Roadmap;
import com.boogilog.api.roadmap.plan.RoadmapRepository;
import com.boogilog.api.roadmap.plan.RoadmapService;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.senior.SeniorPicker.Candidate;
import com.boogilog.api.roadmap.senior.SeniorPicker.Pick;
import com.boogilog.api.roadmap.senior.dto.SeniorResponse;
import com.boogilog.api.roadmap.senior.dto.SeniorRoadmapResponse;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 선배 추천과 선배 로드맵 보기. 추천에는 미니홈피를 공개한 사람(HOMEPAGE, FORK)이 나오고,
 * 로드맵 보기와 Fork 는 공개 설정이 FORK 이고 대표 로드맵이 있는 사람만 된다.
 * 같은 트랙 선배 중 진로가 비슷한 순 (SeniorPicker). 선배 = 나보다 먼저 입학한 사람 (내 프로필이 없으면 모두).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SeniorService {

    private static final String UNKNOWN_NAME = "이름 없는 선배";
    private static final int MAX_LIMIT = 20;

    private final SeniorUserRepository userRepository;
    private final SeniorPrivacyRepository privacyRepository;
    private final SeniorLikeRepository likeRepository;
    private final SeniorVisitRepository visitRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final AcademicUnitRepository unitRepository;
    private final RoadmapRepository roadmapRepository;
    private final RoadmapService roadmapService;
    private final com.boogilog.api.hompy.home.HomeAccess homeAccess;

    public List<SeniorResponse> recommend(Long userId, String unitId, String career, int limit) {
        Set<String> units;
        if (unitId != null && !unitId.isBlank()) {
            if (!unitRepository.existsById(unitId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "트랙을 찾을 수 없어요: " + unitId);
            }
            units = Set.of(unitId);
        } else {
            units = userId == null ? Set.of() : trackRepository.findByUserIdOrderByTrackSlot(userId).stream()
                    .map(StudentTrack::getAcademicUnitId).collect(Collectors.toSet());
        }
        return recommend(userId, units, career, null, Math.max(1, Math.min(MAX_LIMIT, limit)));
    }

    /** units 가 비어 있으면 모든 트랙의 선배. career·interests 를 둘 다 비우면 내 프로필의 희망 진로·관심사로 비교한다 */
    public List<SeniorResponse> recommend(Long userId, Set<String> units, String career, String interests,
                                          int limit) {
        StudentProfile me = userId == null ? null : profileRepository.findById(userId).orElse(null);
        Integer myAdmission = me == null ? null : me.getAdmissionYear();
        boolean useProfile = me != null && isBlank(career) && isBlank(interests);
        String myCareer = useProfile ? me.getDesiredCareer() : career;
        String myInterests = useProfile ? me.getInterests() : interests;
        Set<String> myTracks = new HashSet<>(units);
        if (userId != null) {
            trackRepository.findByUserIdOrderByTrackSlot(userId).forEach(t -> myTracks.add(t.getAcademicUnitId()));
        }
        Map<Long, SeniorPrivacy.Scope> visibility = privacyRepository
                .findByVisibilityIn(List.of(SeniorPrivacy.Scope.HOMEPAGE, SeniorPrivacy.Scope.FORK)).stream()
                .collect(Collectors.toMap(SeniorPrivacy::getUserId, SeniorPrivacy::getVisibility));
        List<Long> open = visibility.keySet().stream().filter(id -> !id.equals(userId)).toList();
        if (open.isEmpty()) {
            return List.of();
        }
        // 로드맵(졸업 후 계획 포함)은 Fork 까지 허용한 선배 것만 읽는다
        Map<Long, Roadmap> roadmaps = roadmapRepository.findPrimaryByUserIds(open).stream()
                .filter(r -> visibility.get(r.getUserId()) == SeniorPrivacy.Scope.FORK)
                .collect(Collectors.toMap(Roadmap::getUserId, Function.identity(), (a, b) -> a));
        Map<Long, List<String>> tracks = trackRepository.findByUserIdInOrderByUserIdAscTrackSlotAsc(open).stream()
                .collect(Collectors.groupingBy(StudentTrack::getUserId,
                        Collectors.mapping(StudentTrack::getAcademicUnitId, Collectors.toList())));
        Map<Long, StudentProfile> profiles = new LinkedHashMap<>();
        for (StudentProfile p : profileRepository.findAllById(open)) {
            boolean senior = myAdmission == null || p.getAdmissionYear() < myAdmission;
            boolean sameTrack = units.isEmpty()
                    || tracks.getOrDefault(p.getUserId(), List.of()).stream().anyMatch(units::contains);
            if (senior && sameTrack) {
                profiles.put(p.getUserId(), p);
            }
        }
        if (profiles.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> likes = counts(likeRepository.countByOwners(profiles.keySet()));
        Map<Long, Long> visits = counts(visitRepository.countByOwners(profiles.keySet()));
        List<Candidate> candidates = profiles.values().stream().map(p -> new Candidate(p.getUserId(),
                (int) tracks.getOrDefault(p.getUserId(), List.of()).stream().filter(myTracks::contains).count(),
                p.getDesiredCareer(), roadmaps.containsKey(p.getUserId())
                        ? roadmaps.get(p.getUserId()).getPostgradPlan() : null, p.getInterests(),
                likes.getOrDefault(p.getUserId(), 0L), visits.getOrDefault(p.getUserId(), 0L))).toList();

        List<Pick> picks = SeniorPicker.pick(candidates, myCareer, myInterests, limit);
        List<Long> pickedIds = picks.stream().map(Pick::userId).toList();
        Map<Long, String> names = new java.util.HashMap<>();
        userRepository.findAllById(pickedIds).forEach(u -> names.put(u.getId(),
                java.util.Objects.requireNonNullElse(homeAccess.publicName(u.getId(), userId), u.getDisplayName())));
        Map<String, String> unitNames = unitRepository.findAllById(pickedIds.stream()
                        .flatMap(id -> tracks.getOrDefault(id, List.of()).stream()).distinct().toList()).stream()
                .collect(Collectors.toMap(AcademicUnit::getUnitId, AcademicUnit::getDisplayName));

        List<SeniorResponse> result = new ArrayList<>();
        for (Pick pick : picks) {
            Long id = pick.userId();
            StudentProfile p = profiles.get(id);
            Roadmap r = roadmaps.get(id);
            result.add(new SeniorResponse(id, names.getOrDefault(id, UNKNOWN_NAME), p.getAvatarKey(),
                    p.getCurrentGrade(), tracks.getOrDefault(id, List.of()).stream()
                    .map(t -> unitNames.getOrDefault(t, t)).toList(),
                    p.getDesiredCareer(), pick.match(), likes.getOrDefault(id, 0L), visits.getOrDefault(id, 0L),
                    r != null, r == null ? null : r.getId(), r == null ? null : r.getTitle(),
                    reason(pick, p.getDesiredCareer(), tracks.getOrDefault(id, List.of()).stream().filter(myTracks::contains)
                            .map(t -> unitNames.getOrDefault(t, t)).toList())));
        }
        return result;
    }

    public SeniorRoadmapResponse primaryRoadmap(Long userId, Long ownerId) {
        if (!ownerId.equals(userId)) {
            requireOpen(ownerId);
        }
        Roadmap roadmap = roadmapRepository.findPrimaryByUserIds(List.of(ownerId)).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("ROADMAP_NOT_FOUND", "대표 로드맵이 아직 없어요"));
        return publicView(roadmap);
    }

    /** Fork 할 수 있는 로드맵인지 확인하고 공개용 내용을 돌려준다. 공개한 선배의 대표 로드맵만 된다 */
    public SeniorRoadmapResponse forkable(Long userId, Long roadmapId) {
        Roadmap roadmap = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> ApiException.notFound("ROADMAP_NOT_FOUND", "로드맵을 찾을 수 없어요"));
        if (roadmap.isOwnedBy(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "내 로드맵은 Fork 할 수 없어요");
        }
        requireOpen(roadmap.getUserId());
        if (!roadmap.isPrimary()) {
            throw ApiException.forbidden("선배의 대표 로드맵만 Fork 할 수 있어요");
        }
        return publicView(roadmap);
    }

    private void requireOpen(Long ownerId) {
        boolean open = privacyRepository.findById(ownerId)
                .map(p -> p.getVisibility() == SeniorPrivacy.Scope.FORK).orElse(false);
        if (!open) {
            throw ApiException.forbidden("로드맵을 공개하지 않은 사용자예요");
        }
    }

    private SeniorRoadmapResponse publicView(Roadmap roadmap) {
        SeniorPrivacy privacy = privacyRepository.findById(roadmap.getUserId()).orElse(null);
        boolean showStatus = privacy != null && privacy.isShowCourseCompletions();
        boolean showPoints = privacy != null && privacy.isShowProgramPoints();
        List<RoadmapResponse.Semester> semesters = roadmapService.view(roadmap).semesters().stream()
                .map(s -> new RoadmapResponse.Semester(s.year(), s.semester(), s.credits(), s.blocks().stream()
                        .map(b -> new RoadmapResponse.Block(b.id(), b.blockType(), b.courseCode(), b.programId(),
                                b.title(), b.category(), b.credits(), showPoints ? b.points() : null,
                                showStatus ? b.status() : null, null, null, b.sortOrder()))
                        .toList()))
                .toList();
        String name = userRepository.findById(roadmap.getUserId())
                .map(u -> java.util.Objects.requireNonNullElse(homeAccess.publicName(u.getId(), null), u.getDisplayName()))
                .orElse(UNKNOWN_NAME);
        return new SeniorRoadmapResponse(roadmap.getId(), roadmap.getUserId(), name, roadmap.getTitle(),
                roadmap.getPostgradPlan(), semesters);
    }

    /** 예: "웹공학트랙이 같고 희망 진로(백엔드 개발자)도 같아요", "웹공학트랙이 같고 진로·관심사(데이터)가 비슷해요" */
    private static String reason(Pick pick, String career, List<String> sharedTracks) {
        String track = String.join("·", sharedTracks);
        if (pick.match() == SeniorPicker.Match.SAME_CAREER) {
            return track.isEmpty() ? "희망 진로(" + career.trim() + ")가 같아요"
                    : track + "이 같고 희망 진로(" + career.trim() + ")도 같아요";
        }
        String words = pick.matchedWords().stream().limit(3).collect(Collectors.joining(", "));
        if (words.isEmpty()) {
            return track.isEmpty() ? "미니홈피를 공개한 선배예요" : track + "이 같아요";
        }
        return (track.isEmpty() ? "" : track + "이 같고 ") + "진로·관심사(" + words + ")가 비슷해요";
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static Map<Long, Long> counts(List<OwnerCount> rows) {
        Map<Long, Long> map = new HashMap<>();
        rows.forEach(r -> map.put(r.getUserId(), r.getTotal()));
        return map;
    }
}
