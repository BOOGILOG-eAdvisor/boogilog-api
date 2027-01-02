package com.boogilog.api.roadmap.career;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.career.dto.CareerResponse;
import com.boogilog.api.roadmap.career.dto.CareerSuggestionRequest;
import com.boogilog.api.roadmap.career.dto.CareerSuggestionResponse;
import com.boogilog.api.roadmap.career.dto.PopularCareerResponse;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.senior.SeniorPrivacy;
import com.boogilog.api.roadmap.senior.SeniorPrivacyRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 진로 목록·인기 진로·자동 추천. 진로 이름은 트랙가이드북 기준 (TrackCareerCatalog) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CareerService {

    static final int MAX_POPULAR = 5;
    /** 상상력인재학부처럼 아직 트랙을 안 정한 소속. 어느 트랙이든 갈 수 있으니 전체를 본다 */

    private final TrackCareerCatalog catalog;
    private final AcademicUnitRepository unitRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final SeniorPrivacyRepository privacyRepository;

    public List<CareerResponse> careers(Long userId, String unitId) {
        Map<String, AcademicUnit> all = allUnits();
        Set<String> units = targetUnits(userId, toList(unitId), all);
        return catalog.all().stream()
                .filter(c -> units.contains(c.unitId()))
                .sorted(Comparator.comparingInt(TrackCareer::priority))
                .map(c -> new CareerResponse(c.career(), c.unitId(), all.get(c.unitId()).getDisplayName(),
                        c.priority()))
                .toList();
    }

    public List<PopularCareerResponse> popular(Long userId, String unitId, CareerScope scope) {
        Map<String, AcademicUnit> all = allUnits();
        return popular(userId, targetUnits(userId, toList(unitId), all), scope, all);
    }

    public CareerSuggestionResponse suggest(Long userId, CareerSuggestionRequest req) {
        if (isEmpty(req.keywords()) && isEmpty(req.topJobs())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "관심 키워드를 하나 이상 골라 주세요");
        }
        Map<String, AcademicUnit> all = allUnits();
        Set<String> units = targetUnits(userId, req.unitIds(), all);
        Map<String, String> names = units.stream()
                .collect(Collectors.toMap(Function.identity(), id -> all.get(id).getDisplayName()));
        return new CareerSuggestionResponse(
                CareerSuggester.suggest(catalog.all(), names, req.keywords(), req.topJobs()),
                popular(userId, units, CareerScope.TRACK, all));
    }

    /**
     * 선배 = 나보다 먼저 입학한 사람 (내 프로필이 없으면 모두). 미니홈피를 비공개로 둔 사람은 세지 않는다.
     * 인원이 적은 트랙에서는 "1명"만으로도 누구인지 짐작할 수 있어서다.
     */
    private List<PopularCareerResponse> popular(Long userId, Set<String> units, CareerScope scope,
                                                Map<String, AcademicUnit> all) {
        Set<String> targets = scope == CareerScope.DEPARTMENT ? sameDepartment(units, all) : units;
        Integer myAdmission = userId == null ? null
                : profileRepository.findById(userId).map(StudentProfile::getAdmissionYear).orElse(null);
        List<Long> visible = privacyRepository.findAll().stream()
                .filter(p -> p.getVisibility() != SeniorPrivacy.Scope.PRIVATE)
                .map(SeniorPrivacy::getUserId).filter(id -> !id.equals(userId)).toList();
        Map<Long, List<String>> tracks = trackRepository.findByUserIdInOrderByUserIdAscTrackSlotAsc(visible).stream()
                .collect(Collectors.groupingBy(StudentTrack::getUserId,
                        Collectors.mapping(StudentTrack::getAcademicUnitId, Collectors.toList())));

        Map<String, String> names = new HashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (StudentProfile p : profileRepository.findAllById(visible)) {
            String career = p.getDesiredCareer();
            boolean senior = myAdmission == null
                    || (p.getAdmissionYear() != null && p.getAdmissionYear() < myAdmission);
            if (senior && career != null && !career.isBlank()
                    && belongsTo(p, tracks.getOrDefault(p.getUserId(), List.of()), targets)) {
                // "백엔드개발자"와 "백엔드 개발자"는 같은 진로로 센다
                String key = CareerSuggester.compact(career);
                names.putIfAbsent(key, career.trim());
                counts.merge(key, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .map(e -> new PopularCareerResponse(names.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(PopularCareerResponse::count).reversed()
                        .thenComparing(PopularCareerResponse::career))
                .limit(MAX_POPULAR).toList();
    }

    /** 트랙을 고른 사람은 그 트랙으로, 안 고른 사람은 입학한 학과로 본다 */
    private static boolean belongsTo(StudentProfile p, List<String> tracks, Set<String> targets) {
        if (tracks.isEmpty()) {
            return p.getAdmissionUnitId() != null && targets.contains(p.getAdmissionUnitId());
        }
        return tracks.stream().anyMatch(targets::contains);
    }

    /** 요청한 트랙 → 내 1·2트랙 → 내 입학 학과 → 전체 순. 트랙 전 학부(상상력인재학부 등)가 있으면 전체로 넓힌다 */
    private Set<String> targetUnits(Long userId, List<String> requested, Map<String, AcademicUnit> all) {
        Set<String> units = new LinkedHashSet<>();
        if (!isEmpty(requested)) {
            requested.stream().filter(id -> id != null && !id.isBlank()).map(String::trim).forEach(units::add);
            units.forEach(id -> {
                if (!all.containsKey(id)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "트랙을 찾을 수 없어요: " + id);
                }
            });
        } else if (userId != null) {
            trackRepository.findByUserIdOrderByTrackSlot(userId).forEach(t -> units.add(t.getAcademicUnitId()));
            if (units.isEmpty()) {
                profileRepository.findById(userId).map(StudentProfile::getAdmissionUnitId).ifPresent(units::add);
            }
            units.retainAll(all.keySet());
        }
        boolean undecided = units.stream().anyMatch(id -> all.get(id).isUndecided());
        if (units.isEmpty() || undecided) {
            return all.keySet();
        }
        // 컴퓨터공학부처럼 트랙 전 학부면 같은 학부 트랙까지 본다
        Set<String> parents = units.stream().map(all::get).filter(AcademicUnit::isTrackParent)
                .map(AcademicUnit::getDepartmentName).collect(Collectors.toSet());
        if (!parents.isEmpty()) {
            all.values().stream().filter(u -> parents.contains(u.getDepartmentName()))
                    .forEach(u -> units.add(u.getUnitId()));
        }
        return units;
    }

    /** 같은 학부의 모든 트랙. 학부가 없는 학과는 자기 자신만 */
    private static Set<String> sameDepartment(Set<String> units, Map<String, AcademicUnit> all) {
        Set<String> departments = units.stream().map(id -> all.get(id).getDepartmentName()).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<String> result = new LinkedHashSet<>(units);
        all.values().stream()
                .filter(u -> u.getDepartmentName() != null && departments.contains(u.getDepartmentName()))
                .forEach(u -> result.add(u.getUnitId()));
        return result;
    }

    private Map<String, AcademicUnit> allUnits() {
        return unitRepository.findAll().stream()
                .collect(Collectors.toMap(AcademicUnit::getUnitId, Function.identity()));
    }

    private static List<String> toList(String unitId) {
        return unitId == null || unitId.isBlank() ? List.of() : List.of(unitId);
    }

    private static boolean isEmpty(Collection<String> values) {
        return values == null || values.stream().allMatch(v -> v == null || v.isBlank());
    }
}
