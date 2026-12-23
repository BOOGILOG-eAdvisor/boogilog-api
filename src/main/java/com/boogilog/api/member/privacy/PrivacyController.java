package com.boogilog.api.member.privacy;

import com.boogilog.api.member.privacy.dto.PrivacyRequest;
import com.boogilog.api.member.privacy.dto.PrivacyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "공개 설정", description = "PRIVATE / HOMEPAGE / FORK")
@RestController
@RequiredArgsConstructor
public class PrivacyController {

    private final PrivacyService privacyService;

    @Operation(summary = "내 공개 설정 보기", description = "저장한 적 없으면 전부 비공개(PRIVATE)로 보여 줘요")
    @GetMapping("/me/privacy")
    public PrivacyResponse get(@RequestHeader("X-User-Id") Long userId) {
        return privacyService.get(userId);
    }

    @Operation(summary = "내 공개 설정 저장",
            description = "{\"visibility\": \"FORK\", \"showStudentNumber\": false, \"showCourseCompletions\": true, \"showProgramPoints\": true}")
    @PutMapping("/me/privacy")
    public PrivacyResponse save(@RequestHeader("X-User-Id") Long userId,
                                @Valid @RequestBody PrivacyRequest request) {
        return privacyService.save(userId, request);
    }
}
