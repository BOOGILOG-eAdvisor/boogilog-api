package com.boogilog.api.hompy.home;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.member.privacy.FieldScope;
import com.boogilog.api.member.privacy.PrivacyFields;
import com.boogilog.api.member.privacy.PrivacyService;
import com.boogilog.api.member.privacy.PrivacySetting;
import com.boogilog.api.member.privacy.Visibility;
import com.boogilog.api.member.profile.MemberProfileRepository;
import com.boogilog.api.member.profile.MemberTrackRepository;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentTrack;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 부기홈(미니홈피)을 누가 볼 수 있는지, 항목(학번·목표·게시글…)을 누가 볼 수 있는지 한곳에서 정한다.
 * 미니홈피·질문함·목표·게시글이 같이 쓴다.
 *
 * 보는 사람: 주인 / 같은 트랙 학생 / 다른 트랙 학생 / 로그인 안 한 사람(viewerId = null)
 * - visibility=PRIVATE → 주인만
 * - home=TRACK → 주인과 같은 트랙 학생만, home=ALL → 누구나 (로그인 안 한 사람도 부기홈은 보임)
 * - 항목: ALL은 로그인한 학생, TRACK은 같은 트랙 학생, ME는 주인만. 로그인 안 한 사람은 항목을 못 봄
 */
@Component
@RequiredArgsConstructor
public class HomeAccess {

    private final MemberProfileRepository profileRepository;
    private final MemberUserRepository userRepository;
    private final MemberTrackRepository trackRepository;
    private final PrivacyService privacyService;
    private final HomeIntroRepository introRepository;
    private final AcademicUnitRepository unitRepository;

    /** 소수 조합 보호 기준: 같은 학번·트랙이 이보다 적으면 학번을 "20학번대"로 */
    private static final int SMALL_GROUP = 5;

    /** 부기홈을 볼 수 있는지 확인하고 공개 설정을 돌려준다. 없으면 404, 못 보면 403 */
    public PrivacySetting checkHome(Long ownerId, Long viewerId) {
        if (!profileRepository.existsById(ownerId) && !userRepository.existsById(ownerId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MINIHOME_NOT_FOUND", "부기홈을 찾을 수 없어요");
        }
        PrivacySetting privacy = privacyService.find(ownerId);
        if (Objects.equals(ownerId, viewerId)) {
            return privacy;
        }
        if (privacy.getVisibility() == Visibility.PRIVATE) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PRIVATE_MINIHOME", "비공개 부기홈이에요");
        }
        if (privacy.fieldScopes().get(PrivacyFields.HOME) == FieldScope.TRACK && !sameTrack(ownerId, viewerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TRACK_ONLY_MINIHOME", "같은 트랙 학생에게만 공개된 부기홈이에요");
        }
        return privacy;
    }

    /** checkHome과 같지만 예외 대신 true/false (없는 부기홈이면 false) */
    public boolean canViewHome(Long ownerId, Long viewerId) {
        try {
            checkHome(ownerId, viewerId);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    /** 이 항목을 보는 사람이 볼 수 있는지 (부기홈 자체를 볼 수 있다는 건 따로 확인) */
    public boolean canSee(PrivacySetting privacy, Long ownerId, Long viewerId, String field) {
        if (Objects.equals(ownerId, viewerId)) {
            return true;
        }
        if (viewerId == null) {
            return false;
        }
        FieldScope scope = privacy.fieldScopes().getOrDefault(field, FieldScope.ME);
        return scope == FieldScope.ALL || (scope == FieldScope.TRACK && sameTrack(ownerId, viewerId));
    }

    public PrivacySetting privacyOf(Long ownerId) {
        return privacyService.find(ownerId);
    }

    /** 공개 설정을 따른 이름 */
    public String publicName(Long ownerId, Long viewerId) {
        return displayName(privacyService.find(ownerId), ownerId, viewerId);
    }

    public boolean canSee(Long ownerId, Long viewerId, String field) {
        return canSee(privacyService.find(ownerId), ownerId, viewerId, field);
    }

    /**
     * 보는 사람에게 보일 이름. 주인에게는 항상 실명.
     * REAL 실명 / NICK 별명(없으면 익명) / ANON "25학번 웹공학트랙 부기"
     */
    public String displayName(PrivacySetting privacy, Long ownerId, Long viewerId) {
        String real = userRepository.findById(ownerId).map(User::getDisplayName).orElse(null);
        if (Objects.equals(ownerId, viewerId)) {
            return real;
        }
        return switch (privacy.getDisplayNameMode()) {
            case REAL -> real;
            case NICK -> introRepository.findById(ownerId).map(HomeIntro::getNickname).filter(n -> n != null && !n.isBlank())
                    .orElseGet(() -> anonymousName(ownerId));
            case ANON -> anonymousName(ownerId);
        };
    }

    /**
     * 보는 사람에게 보일 학번 표시 ("25학번"). 학번 항목을 볼 수 없으면 null.
     * 소수 조합 보호가 켜져 있고 같은 학번·트랙이 5명 미만이면 "20학번대"
     */
    public String classOf(PrivacySetting privacy, Long ownerId, Long viewerId) {
        StudentProfile p = profileRepository.findById(ownerId).orElse(null);
        if (p == null || p.getAdmissionYear() == null || !canSee(privacy, ownerId, viewerId, PrivacyFields.STUDENT_NUMBER)) {
            return null;
        }
        int yy = p.getAdmissionYear() % 100;
        if (!Objects.equals(ownerId, viewerId) && privacy.isSmallGroupGuard() && isSmallGroup(ownerId, p.getAdmissionYear())) {
            return String.format("%d0학번대", yy / 10);
        }
        return String.format("%02d학번", yy);
    }

    private boolean isSmallGroup(Long ownerId, Integer year) {
        String track1 = trackRepository.findByUserIdOrderByTrackSlotAsc(ownerId).stream()
                .findFirst().map(StudentTrack::getAcademicUnitId).orElse(null);
        return track1 == null || introRepository.countSameYearAndTrack(year, track1) < SMALL_GROUP;
    }

    private String anonymousName(Long ownerId) {
        StudentProfile p = profileRepository.findById(ownerId).orElse(null);
        String year = (p == null || p.getAdmissionYear() == null) ? "" : String.format("%02d학번 ", p.getAdmissionYear() % 100);
        String track = trackRepository.findByUserIdOrderByTrackSlotAsc(ownerId).stream().findFirst()
                .flatMap(t -> unitRepository.findById(t.getAcademicUnitId()))
                .map(AcademicUnit::getUnitName).map(n -> n + " ").orElse("");
        return year + track + "부기";
    }

    /** 1·2트랙 중 하나라도 같으면 같은 트랙 */
    public boolean sameTrack(Long a, Long b) {
        if (a == null || b == null) {
            return false;
        }
        Set<String> mine = tracks(a);
        return tracks(b).stream().anyMatch(mine::contains);
    }

    private Set<String> tracks(Long userId) {
        return trackRepository.findByUserIdOrderByTrackSlotAsc(userId).stream()
                .map(StudentTrack::getAcademicUnitId)
                .collect(Collectors.toSet());
    }
}
