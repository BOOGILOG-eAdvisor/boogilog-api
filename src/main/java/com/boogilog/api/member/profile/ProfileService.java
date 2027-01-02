package com.boogilog.api.member.profile;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.member.profile.dto.ProfileRequest;
import com.boogilog.api.member.profile.dto.ProfileResponse;
import com.boogilog.api.member.profile.dto.TrackRequest;
import com.boogilog.api.member.profile.dto.TrackResponse;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentTrack;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileService {

    private static final Set<String> AVATARS = Set.of("MALE", "FEMALE");

    private final MemberProfileRepository profileRepository;
    private final MemberTrackRepository trackRepository;

    public ProfileResponse getProfile(Long userId) {
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "프로필을 먼저 입력해 주세요"));
        return ProfileResponse.from(profile);
    }

    /** 없으면 새로 만들고, 있으면 전체를 바꾼다 (PUT) */
    @Transactional
    public ProfileResponse saveProfile(Long userId, ProfileRequest req) {
        if (profileRepository.existsByStudentNumberAndUserIdNot(req.studentNumber(), userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "이미 다른 계정에 등록된 학번이에요");
        }
        if (req.avatarKey() != null && !AVATARS.contains(req.avatarKey())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "캐릭터는 MALE 또는 FEMALE 중에 골라 주세요");
        }
        String interests = (req.interests() == null) ? null
                : String.join(ProfileResponse.SEPARATOR, req.interests().stream().map(String::trim).toList());

        // 새 프로필은 값을 다 채운 뒤에 저장한다 (빈 프로필을 먼저 저장하면 MySQL NOT NULL 에러)
        StudentProfile profile = profileRepository.findById(userId)
                .orElseGet(() -> new StudentProfile(userId));
        profile.update(req.studentNumber(), req.admissionYear(), req.currentGrade(),
                req.admissionUnitId(), req.admissionType(), req.desiredCareer(),
                interests, req.bio(), req.avatarKey());
        return ProfileResponse.from(profileRepository.save(profile));
    }

    public TrackResponse getTracks(Long userId) {
        return TrackResponse.from(trackRepository.findByUserIdOrderByTrackSlotAsc(userId));
    }

    /**
     * 1·2트랙을 정한다. track2가 null이면 2트랙 없이 저장.
     * ERD상 같은 트랙을 두 칸에 둘 수 없어서, 1·2트랙을 서로 바꾸는 경우에도 에러가 안 나게
     * 기존 선택을 먼저 지우고(flush로 DB에 바로 반영) 새로 넣는다.
     */
    @Transactional
    public TrackResponse saveTracks(Long userId, TrackRequest req) {
        String track2 = (req.track2() == null || req.track2().isBlank()) ? null : req.track2();
        if (req.track1().equals(track2)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "1트랙과 2트랙은 서로 달라야 해요");
        }
        trackRepository.deleteAllInBatch(trackRepository.findByUserIdOrderByTrackSlotAsc(userId));
        trackRepository.flush();

        trackRepository.save(new StudentTrack(userId, 1, req.track1()));
        if (track2 != null) {
            trackRepository.save(new StudentTrack(userId, 2, track2));
        }
        return TrackResponse.from(trackRepository.findByUserIdOrderByTrackSlotAsc(userId));
    }
}
