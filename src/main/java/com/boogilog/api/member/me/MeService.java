package com.boogilog.api.member.me;

import com.boogilog.api.member.me.dto.MeResponse;
import com.boogilog.api.member.privacy.PrivacyService;
import com.boogilog.api.member.profile.MemberProfileRepository;
import com.boogilog.api.member.profile.MemberTrackRepository;
import com.boogilog.api.member.profile.dto.TrackResponse;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import com.boogilog.api.roadmap.student.StudentProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** GET /me 와 메인 대시보드가 같이 쓰는 "내 기본 정보" */
@Service
@RequiredArgsConstructor
public class MeService {

    private final MemberUserRepository userRepository;
    private final MemberProfileRepository profileRepository;
    private final MemberTrackRepository trackRepository;
    private final PrivacyService privacyService;

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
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
