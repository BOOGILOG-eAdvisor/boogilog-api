package com.boogilog.api.roadmap.senior;

import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 같은 진로 선배들이 어느 트랙을 골랐는지 (트랙 추천 점수에 쓴다).
 * 희망 진로가 똑같은 선배로 세고, 한 명도 없으면 비슷한 진로("게임·그래픽" ↔ "게임 원화가") 선배로 센다.
 * 선배 = 미니홈피가 비공개가 아니고 나보다 먼저 입학한 사람 (내 프로필이 없으면 모두). 누구인지는 돌려주지 않는다.
 */
@Component
@RequiredArgsConstructor
public class SeniorCareers {

    /** "개발자"처럼 흔한 낱말(1점)만 겹친 선배는 비슷한 진로로 보지 않는다 */
    private static final int SIMILAR_MIN_SCORE = 3;

    private final SeniorPrivacyRepository privacyRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;

    /** 트랙 id → 같은 진로 선배 중 그 트랙을 고른 비율 (0~1). 해당하는 선배가 없으면 빈 값 */
    @Transactional(readOnly = true)
    public Map<String, Double> trackShares(Long userId, String career) {
        if (career == null || career.isBlank()) {
            return Map.of();
        }
        Integer myAdmission = userId == null ? null
                : profileRepository.findById(userId).map(StudentProfile::getAdmissionYear).orElse(null);
        List<Long> open = privacyRepository
                .findByVisibilityIn(List.of(SeniorPrivacy.Scope.HOMEPAGE, SeniorPrivacy.Scope.FORK)).stream()
                .map(SeniorPrivacy::getUserId).filter(id -> !id.equals(userId)).toList();
        Map<Long, StudentProfile> seniors = profileRepository.findAllById(open).stream()
                .filter(p -> myAdmission == null
                        || (p.getAdmissionYear() != null && p.getAdmissionYear() < myAdmission))
                .collect(Collectors.toMap(StudentProfile::getUserId, Function.identity()));
        List<SeniorPicker.Pick> picks = SeniorPicker.pick(seniors.values().stream()
                .map(p -> new SeniorPicker.Candidate(p.getUserId(), 0, p.getDesiredCareer(), null, null, 0, 0))
                .toList(), career, null, seniors.size());
        Set<Long> matched = ids(picks, p -> p.match() == SeniorPicker.Match.SAME_CAREER);
        if (matched.isEmpty()) {
            matched = ids(picks, p -> p.score() >= SIMILAR_MIN_SCORE);
        }
        if (matched.isEmpty()) {
            return Map.of();
        }

        Map<Long, Set<String>> chosen = trackRepository.findByUserIdInOrderByUserIdAscTrackSlotAsc(matched).stream()
                .collect(Collectors.groupingBy(StudentTrack::getUserId,
                        Collectors.mapping(StudentTrack::getAcademicUnitId, Collectors.toSet())));
        Map<String, Integer> counts = new HashMap<>();
        for (Long id : matched) {
            // 트랙을 안 고른 사람(학과 입학 등)은 입학한 학과로 본다
            Set<String> units = new HashSet<>(chosen.getOrDefault(id, Set.of()));
            if (units.isEmpty() && seniors.get(id).getAdmissionUnitId() != null) {
                units.add(seniors.get(id).getAdmissionUnitId());
            }
            units.forEach(u -> counts.merge(u, 1, Integer::sum));
        }
        int total = matched.size();
        return counts.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> (double) e.getValue() / total));
    }

    private static Set<Long> ids(List<SeniorPicker.Pick> picks, Predicate<SeniorPicker.Pick> test) {
        return picks.stream().filter(test).map(SeniorPicker.Pick::userId).collect(Collectors.toSet());
    }
}
