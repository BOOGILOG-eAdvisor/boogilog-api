package com.boogilog.api.member.banner;

import com.boogilog.api.member.banner.dto.BannerResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 정보")
@RestController
@RequiredArgsConstructor
public class BannerController {

    private final BannerService service;

    @Operation(summary = "메인 추천 배너",
            description = "학사일정·목표·질문함·전공필수·비교과 데이터를 보고 지금 챙길 것을 급한 순서로 최대 6장. "
                    + "basis에 근거 데이터가 들어 있어요")
    @GetMapping("/me/banners")
    public List<BannerResponse> banners(@RequestHeader("X-User-Id") Long userId) {
        return service.banners(userId);
    }
}
