package com.boogilog.api.member.profile;

import com.boogilog.api.member.profile.dto.ProfileRequest;
import com.boogilog.api.member.profile.dto.ProfileResponse;
import com.boogilog.api.member.profile.dto.TrackRequest;
import com.boogilog.api.member.profile.dto.TrackResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "프로필", description = "학적 정보, 1·2트랙 선택")
@RestController
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @Operation(summary = "내 프로필 보기", description = "아직 입력 안 했으면 404")
    @GetMapping("/me/profile")
    public ProfileResponse getProfile(@RequestHeader("X-User-Id") Long userId) {
        return profileService.getProfile(userId);
    }

    @Operation(summary = "내 프로필 저장", description = "없으면 만들고 있으면 전체를 바꿔요. interests는 [\"게임\",\"코딩\"] 배열")
    @PutMapping("/me/profile")
    public ProfileResponse saveProfile(@RequestHeader("X-User-Id") Long userId,
                                       @Valid @RequestBody ProfileRequest request) {
        return profileService.saveProfile(userId, request);
    }

    @Operation(summary = "내 트랙 보기")
    @GetMapping("/me/tracks")
    public TrackResponse getTracks(@RequestHeader("X-User-Id") Long userId) {
        return profileService.getTracks(userId);
    }

    @Operation(summary = "1·2트랙 선택", description = "{\"track1\": \"T038\", \"track2\": \"T039\"}. track2를 null로 보내면 2트랙 해제")
    @PutMapping("/me/tracks")
    public TrackResponse saveTracks(@RequestHeader("X-User-Id") Long userId,
                                    @Valid @RequestBody TrackRequest request) {
        return profileService.saveTracks(userId, request);
    }
}
