package com.boogilog.api.member.me;

import com.boogilog.api.member.me.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 정보")
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;

    @Operation(summary = "내 기본 정보", description = "닉네임, 학년, 1·2트랙, 캐릭터, 공개 범위. profileCompleted가 false면 온보딩으로 보내면 돼요")
    @GetMapping("/me")
    public MeResponse me(@RequestHeader("X-User-Id") Long userId) {
        return meService.me(userId);
    }
}
