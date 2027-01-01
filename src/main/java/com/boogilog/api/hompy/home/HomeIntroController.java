package com.boogilog.api.hompy.home;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.home.dto.IntroRequest;
import com.boogilog.api.hompy.home.dto.IntroResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "부기홈 꾸미기", description = "소개글, BGM, 별명")
@RestController
@RequiredArgsConstructor
public class HomeIntroController {

    private final HomeIntroRepository introRepository;

    @Operation(summary = "내 소개글·BGM·별명")
    @GetMapping("/me/intro")
    @Transactional(readOnly = true)
    public IntroResponse get(@RequestHeader("X-User-Id") Long userId) {
        return IntroResponse.from(find(userId));
    }

    @Operation(summary = "소개글·BGM·별명 저장", description = "바꿀 값만 보내요. \"\"를 보내면 지워져요. 프로필이 없으면 404")
    @PutMapping("/me/intro")
    @Transactional
    public IntroResponse save(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody IntroRequest request) {
        HomeIntro intro = find(userId);
        intro.update(request.intro(), request.bgmTitle(), request.bgmUrl(), request.nickname());
        return IntroResponse.from(intro);
    }

    private HomeIntro find(Long userId) {
        return introRepository.findById(userId).orElseThrow(() ->
                ApiException.notFound("PROFILE_NOT_FOUND", "프로필을 먼저 입력해 주세요"));
    }
}
