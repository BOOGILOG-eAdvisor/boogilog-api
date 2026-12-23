package com.boogilog.api.member.me;

import com.boogilog.api.member.me.dto.MeResponse;
import com.boogilog.api.member.privacy.PrivacyService;
import com.boogilog.api.member.profile.MemberProfileRepository;
import com.boogilog.api.member.profile.MemberTrackRepository;
import com.boogilog.api.member.profile.dto.TrackResponse;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import com.boogilog.api.roadmap.student.StudentProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 정보")
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MemberUserRepository userRepository;
    private final MemberProfileRepository profileRepository;
    private final MemberTrackRepository trackRepository;
    private final PrivacyService privacyService;

    @Operation(summary = "내 기본 정보", description = "닉네임, 학년, 1·2트랙, 캐릭터, 공개 범위. profileCompleted가 false면 온보딩으로 보내면 돼요")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public MeResponse me(@RequestHeader("X-User-Id") Long userId) {
        String displayName = userRepository.findById(userId).map(User::getDisplayName).orElse(null);
        StudentProfile profile = profileRepository.findById(userId).orElse(null);
        TrackResponse tracks = TrackResponse.from(trackRepository.findByUserIdOrderByTrackSlotAsc(userId));
        return new MeResponse(
                userId,
                displayName,
                profile == null ? null : profile.getCurrentGrade(),
                tracks.track1(),
                tracks.track2(),
                profile == null ? null : profile.getAvatarKey(),
                privacyService.find(userId).getVisibility().name(),
                profile != null
        );
    }
}
