package com.boogilog.api.hompy.minihome;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.goal.GoalService;
import com.boogilog.api.hompy.home.HomeAccess;
import com.boogilog.api.hompy.home.HomeIntro;
import com.boogilog.api.hompy.home.HomeIntroRepository;
import com.boogilog.api.hompy.minihome.dto.LikeResponse;
import com.boogilog.api.member.notification.NotificationKind;
import com.boogilog.api.member.notification.NotificationService;
import com.boogilog.api.member.privacy.PrivacyFields;
import com.boogilog.api.hompy.minihome.dto.MinihomeCard;
import com.boogilog.api.hompy.minihome.dto.MinihomeResponse;
import com.boogilog.api.hompy.post.PostRepository;
import com.boogilog.api.hompy.post.PostService;
import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.roomobject.RoomObjectRepository;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import com.boogilog.api.member.privacy.PrivacyService;
import com.boogilog.api.member.privacy.PrivacySetting;
import com.boogilog.api.member.privacy.Visibility;
import com.boogilog.api.member.profile.MemberProfileRepository;
import com.boogilog.api.member.profile.MemberTrackRepository;
import com.boogilog.api.member.profile.dto.ProfileResponse;
import com.boogilog.api.member.profile.dto.TrackResponse;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import com.boogilog.api.roadmap.student.StudentProfile;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MinihomeService {

    private static final int RECENT_POSTS = 5;

    private final MemberUserRepository userRepository;
    private final MemberProfileRepository profileRepository;
    private final MemberTrackRepository trackRepository;
    private final PrivacyService privacyService;
    private final PostRepository postRepository;
    private final PostService postService;
    private final RoomObjectRepository roomObjectRepository;
    private final HomepageVisitRepository visitRepository;
    private final HomepageLikeRepository likeRepository;
    private final MinihomeLookupRepository lookupRepository;
    private final HomeAccess homeAccess;
    private final HomeIntroRepository introRepository;
    private final GoalService goalService;
    private final NotificationService notificationService;
    private final com.boogilog.api.roadmap.school.AcademicUnitRepository unitRepository;

    /**
     * 미니홈피 한 화면. 주인은 언제나 볼 수 있고,
     * 다른 사람은 공개 설정이 HOMEPAGE 또는 FORK일 때만 볼 수 있다.
     * 다른 사람이 보면 방문 기록을 남긴다 (하루 1번).
     */
    @Transactional
    public MinihomeResponse get(Long ownerId, Long viewerId) {
        StudentProfile profile = profileRepository.findById(ownerId).orElse(null);
        User user = userRepository.findById(ownerId).orElse(null);
        boolean isOwner = Objects.equals(ownerId, viewerId);
        PrivacySetting privacy = homeAccess.checkHome(ownerId, viewerId);
        if (!isOwner) {
            recordVisit(ownerId, viewerId);
        }

        TrackResponse tracks = TrackResponse.from(trackRepository.findByUserIdOrderByTrackSlotAsc(ownerId));
        ProfileResponse p = (profile == null) ? null : ProfileResponse.from(profile);
        boolean seeTrack = homeAccess.canSee(privacy, ownerId, viewerId, PrivacyFields.TRACK);
        HomeIntro intro = introRepository.findById(ownerId).orElse(null);

        MinihomeResponse.Owner owner = new MinihomeResponse.Owner(
                ownerId,
                homeAccess.displayName(privacy, ownerId, viewerId),
                (p == null || !isOwner) ? null : p.studentNumber(),
                homeAccess.classOf(privacy, ownerId, viewerId),
                p == null ? null : p.currentGrade(),
                (p == null || !seeTrack) ? null : p.admissionUnitId(),
                seeTrack ? tracks.track1() : null,
                seeTrack ? tracks.track2() : null,
                (p == null || !seeTrack) ? null : p.desiredCareer(),
                (p == null || !seeTrack) ? List.of() : p.interests(),
                p == null ? null : p.bio(),
                p == null ? null : p.avatarKey(),
                intro == null ? null : intro.getIntro(),
                intro == null ? null : intro.getBgmTitle(),
                intro == null ? null : intro.getBgmUrl());

        List<PostResponse> recent = postService.recent(ownerId, viewerId, RECENT_POSTS);
        List<RoomObjectResponse> objects = roomObjectRepository.findByUserIdOrderByAcquiredAtAsc(ownerId).stream()
                .map(object -> RoomObjectResponse.from(object, viewerId))
                .toList();

        return new MinihomeResponse(
                owner,
                privacy.getVisibility().name(),
                isOwner,
                privacy.getVisibility() == Visibility.FORK
                        && homeAccess.canSee(privacy, ownerId, viewerId, PrivacyFields.ROADMAP),
                visits(ownerId),
                likes(ownerId, viewerId),
                postService.pinned(ownerId, viewerId),
                recent,
                objects,
                goalService.list(ownerId, viewerId),
                List.of() // TODO 대표 배지 (user_badges.representative_slot) — 배지 기능 붙으면 채우기
        );
    }

    /** 미니홈피 좋아요. 이미 눌렀으면 그대로 둔다. 내 미니홈피에는 못 누른다. */
    @Transactional
    public LikeResponse like(Long ownerId, Long likerId) {
        if (Objects.equals(ownerId, likerId)) {
            throw ApiException.invalid("내 미니홈피에는 좋아요를 누를 수 없어요");
        }
        homeAccess.checkHome(ownerId, likerId);
        if (!likeRepository.existsById(new HomepageLike.Key(likerId, ownerId))) {
            likeRepository.save(new HomepageLike(likerId, ownerId));
            notificationService.notify(ownerId, likerId, NotificationKind.LIKE,
                    "내 부기홈 ♥ " + likeRepository.countByOwnerUserId(ownerId), "/v2/home");
        }
        return likes(ownerId, likerId);
    }

    /** 좋아요 취소. 안 눌렀으면 아무 일도 안 한다. */
    @Transactional
    public void unlike(Long ownerId, Long likerId) {
        likeRepository.deleteById(new HomepageLike.Key(likerId, ownerId));
    }

    /**
     * 미니홈피 탐색. 공개한 사람만 보여 준다.
     * unitId를 주면 그 트랙을 고른 사람만.
     * sort=likes(기본, 인기순)면 좋아요 많은 순(같으면 방문자 많은 순), recent면 최근에 글 쓴 순.
     */
    public List<MinihomeCard> explore(String unitId, String sort, Long viewerId) {
        Set<Long> candidates = new HashSet<>();
        lookupRepository.findByVisibilityIn(List.of(Visibility.HOMEPAGE, Visibility.FORK))
                .forEach(s -> candidates.add(s.getUserId()));
        if (unitId != null && !unitId.isBlank()) {
            candidates.retainAll(new HashSet<>(lookupRepository.findUserIdsByTrack(unitId)));
        }

        Comparator<MinihomeCard> order = "recent".equals(sort)
                ? Comparator.comparing(MinihomeCard::lastPostAt, Comparator.nullsLast(Comparator.reverseOrder()))
                : Comparator.comparingLong(MinihomeCard::likeCount).reversed()
                        .thenComparing(Comparator.comparingLong(MinihomeCard::totalVisits).reversed());

        return candidates.stream()
                .filter(id -> homeAccess.canViewHome(id, viewerId))
                .map(id -> card(id, viewerId))
                .sorted(order.thenComparing(MinihomeCard::userId))
                .toList();
    }

    private MinihomeCard card(Long userId, Long viewerId) {
        StudentProfile profile = profileRepository.findById(userId).orElse(null);
        PrivacySetting privacy = privacyService.find(userId);
        boolean seeTrack = homeAccess.canSee(privacy, userId, viewerId, PrivacyFields.TRACK);
        TrackResponse tracks = TrackResponse.from(trackRepository.findByUserIdOrderByTrackSlotAsc(userId));
        return new MinihomeCard(
                userId,
                homeAccess.displayName(privacy, userId, viewerId),
                profile == null ? null : profile.getCurrentGrade(),
                seeTrack ? tracks.track1() : null,
                seeTrack ? tracks.track2() : null,
                profile == null ? null : profile.getBio(),
                profile == null ? null : profile.getAvatarKey(),
                privacy.getVisibility() == Visibility.FORK,
                likeRepository.countByOwnerUserId(userId),
                visitRepository.countByOwnerUserId(userId),
                postRepository.countByUserId(userId),
                postRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                        .filter(post -> post.isVisibleTo(null))
                        .findFirst().map(post -> post.getCreatedAt()).orElse(null),
                seeTrack ? unitName(tracks.track1()) : null,
                seeTrack ? unitName(tracks.track2()) : null,
                homeAccess.classOf(privacy, userId, viewerId),
                (profile == null || !seeTrack) ? null : profile.getDesiredCareer(),
                roomObjectRepository.findByUserIdOrderByAcquiredAtAsc(userId).stream()
                        .map(o -> o.getType().name()).toList());
    }

    private String unitName(String unitId) {
        return unitId == null ? null : unitRepository.findById(unitId)
                .map(com.boogilog.api.roadmap.school.AcademicUnit::getDisplayName).orElse(unitId);
    }

    private LikeResponse likes(Long ownerId, Long viewerId) {
        boolean liked = viewerId != null
                && likeRepository.existsById(new HomepageLike.Key(viewerId, ownerId));
        return new LikeResponse(likeRepository.countByOwnerUserId(ownerId), liked);
    }

    private void recordVisit(Long ownerId, Long viewerId) {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        if (viewerId != null
                && visitRepository.existsByOwnerUserIdAndVisitorUserIdAndVisitedAtGreaterThanEqual(ownerId, viewerId, today)) {
            return; // 오늘 이미 온 사람
        }
        visitRepository.save(new HomepageVisit(ownerId, viewerId));
    }

    private MinihomeResponse.Visits visits(Long ownerId) {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        return new MinihomeResponse.Visits(
                visitRepository.countByOwnerUserIdAndVisitedAtGreaterThanEqual(ownerId, today),
                visitRepository.countByOwnerUserId(ownerId));
    }
}
