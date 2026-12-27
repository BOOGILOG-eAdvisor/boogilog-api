package com.boogilog.api.roadmap.senior;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 같은 트랙 선배들이 많이 들은 과목 (초기 로드맵 자동 배치에서 과목 고르는 순서와 추천 이유에 쓴다).
 * 과목을 직접 "추천"한 기록은 DB 에 없어서, 선배가 실제로 듣고 통과한 기록으로 센다.
 *
 * 선배 = 나보다 먼저 입학했고, 비공개가 아니고, 이수 내역 공개를 켠 사람.
 * 한 명만 들은 과목은 "많이 들은" 것이 아니고 누구인지 짐작될 수도 있어서 뺀다.
 */
@Component
@RequiredArgsConstructor
public class SeniorCourses {

    static final int MIN_SENIORS = 2;

    private final SeniorPrivacyRepository privacyRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final CourseCompletionRepository completionRepository;

    /** total = 그 과목을 들은 같은 트랙 선배 수, similar = 그중 진로·관심사가 나와 비슷한 선배 수, seniors = 셀 수 있는 같은 트랙 선배 전체 수 */
    public record Taken(int total, int similar, int seniors) {

        public static final Taken NONE = new Taken(0, 0, 0);

        /** 진로가 비슷한 선배는 두 배로 센다 (직접 정한 값) */
        public int weight() {
            return total + similar;
        }
    }

    /** 트랙 id → 과목코드 → 들은 선배 수 */
    @Transactional(readOnly = true)
    public Map<String, Map<String, Taken>> load(StudentProfile me, Collection<String> trackIds) {
        List<Long> open = privacyRepository
                .findByVisibilityIn(List.of(SeniorPrivacy.Scope.HOMEPAGE, SeniorPrivacy.Scope.FORK)).stream()
                .filter(SeniorPrivacy::isShowCourseCompletions).map(SeniorPrivacy::getUserId)
                .filter(id -> !id.equals(me.getUserId())).toList();
        Map<Long, StudentProfile> seniors = profileRepository.findAllById(open).stream()
                .filter(p -> p.getAdmissionYear() != null && p.getAdmissionYear() < me.getAdmissionYear())
                .collect(Collectors.toMap(StudentProfile::getUserId, p -> p));
        Map<String, Set<Long>> byTrack = trackRepository
                .findByUserIdInOrderByUserIdAscTrackSlotAsc(seniors.keySet()).stream()
                .filter(t -> trackIds.contains(t.getAcademicUnitId()))
                .collect(Collectors.groupingBy(StudentTrack::getAcademicUnitId,
                        Collectors.mapping(StudentTrack::getUserId, Collectors.toSet())));
        Set<Long> sameTrack = byTrack.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        if (sameTrack.isEmpty()) {
            return Map.of();
        }

        Set<Long> similar = SeniorPicker.pick(sameTrack.stream().map(seniors::get)
                        .map(p -> new SeniorPicker.Candidate(p.getUserId(), 0, p.getDesiredCareer(), null,
                                p.getInterests(), 0, 0)).toList(),
                me.getDesiredCareer(), me.getInterests(), sameTrack.size()).stream()
                .filter(p -> p.match() != SeniorPicker.Match.SAME_TRACK).map(SeniorPicker.Pick::userId)
                .collect(Collectors.toSet());

        Map<String, Set<Long>> takers = new HashMap<>();
        for (CourseCompletion c : completionRepository.findByUserIdInAndCompletionStatus(sameTrack,
                CompletionStatus.COMPLETED)) {
            boolean passed = !"F".equalsIgnoreCase(c.getGradeValue()) && !"NP".equalsIgnoreCase(c.getGradeValue());
            if (passed && c.getMatchCode() != null) {
                takers.computeIfAbsent(c.getMatchCode(), k -> new HashSet<>()).add(c.getUserId());
            }
        }

        Map<String, Map<String, Taken>> result = new HashMap<>();
        byTrack.forEach((unit, users) -> {
            Map<String, Taken> counts = new HashMap<>();
            takers.forEach((code, ids) -> {
                int total = (int) ids.stream().filter(users::contains).count();
                if (total >= MIN_SENIORS) {
                    counts.put(code, new Taken(total,
                            (int) ids.stream().filter(users::contains).filter(similar::contains).count(),
                            users.size()));
                }
            });
            result.put(unit, counts);
        });
        return result;
    }
}
