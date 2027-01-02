package com.boogilog.api.ai;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI 추천")
@RestController
@RequiredArgsConstructor
public class AiController {

    private final AiService ai;
    private final GeminiClient gemini;

    @Operation(summary = "AI 다음 학기 추천", description = "6시간 동안 같은 결과. refresh=true 면 새로 (30초에 한 번). source=AI|RULE")
    @GetMapping("/me/ai/advice")
    public AiService.Advice advice(@RequestHeader("X-User-Id") Long userId,
                                   @RequestParam(defaultValue = "false") boolean refresh) {
        return ai.advice(userId, refresh);
    }

    public record PortfolioRequest(String target, List<String> items) {}

    @Operation(summary = "AI 포트폴리오 소개글")
    @PostMapping("/me/ai/portfolio")
    public AiService.PortfolioText portfolio(@RequestHeader("X-User-Id") Long userId, @RequestBody PortfolioRequest req) {
        return ai.portfolio(userId, req.target(), req.items());
    }

    @Operation(summary = "AI 켜져 있는지")
    @GetMapping("/ai/status")
    public Map<String, Object> status() {
        return Map.of("enabled", gemini.enabled());
    }
}
