package com.boogilog.api.ai;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Gemini API (generateContent) 호출. 키(GEMINI_API_KEY)가 없거나 실패하면 빈 값 → 부르는 쪽이 규칙 기반으로 대신한다.
 * 무료 등급은 입력이 학습에 쓰일 수 있어서 이름·학번·이메일은 보내지 않는다.
 */
@Slf4j
@Component
public class GeminiClient {

    private final String key;
    private final List<String> models;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public GeminiClient(@Value("${GEMINI_API_KEY:}") String key,
                        @Value("${GEMINI_MODEL:gemini-3.8-flash,gemini-3.6-flash,gemini-flash-latest}") String models) {
        this.key = key == null ? "" : key.trim();
        this.models = List.of(models.split("\\s*,\\s*"));
    }

    public boolean enabled() {
        return !key.isEmpty();
    }

    /** 답을 JSON 으로 받는다 (responseMimeType=application/json). 실패하면 empty */
    public Optional<JsonNode> json(String system, String prompt) {
        return text(system, prompt, true).flatMap(t -> {
            try {
                return Optional.of(json.readTree(t));
            } catch (RuntimeException e) {
                log.warn("Gemini JSON 읽기 실패: {}", e.getMessage());
                return Optional.empty();
            }
        });
    }

    public Optional<String> text(String system, String prompt, boolean asJson) {
        if (!enabled()) {
            return Optional.empty();
        }
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))),
                "generationConfig", asJson
                        ? Map.of("temperature", 0.4, "maxOutputTokens", 2048, "responseMimeType", "application/json")
                        : Map.of("temperature", 0.4, "maxOutputTokens", 1024));
        for (String model : models) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                                + URLEncoder.encode(model, StandardCharsets.UTF_8) + ":generateContent"))
                        .timeout(Duration.ofSeconds(25))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", key)
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                        .build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 404) {
                    continue; // 없는 모델이면 다음 후보
                }
                if (res.statusCode() != 200) {
                    log.warn("Gemini {} 응답 {}: {}", model, res.statusCode(), shorten(res.body()));
                    if (res.statusCode() == 429 || res.statusCode() >= 500) {
                        continue;
                    }
                    return Optional.empty();
                }
                JsonNode parts = json.readTree(res.body()).path("candidates").path(0).path("content").path("parts");
                StringBuilder sb = new StringBuilder();
                for (JsonNode p : parts) {
                    if (!p.path("thought").asBoolean(false)) {
                        sb.append(p.path("text").asString(""));
                    }
                }
                String out = sb.toString().trim();
                if (!out.isEmpty()) {
                    return Optional.of(out);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            } catch (Exception e) {
                log.warn("Gemini {} 호출 실패: {}", model, e.getMessage());
            }
        }
        return Optional.empty();
    }

    private static String shorten(String s) {
        return s == null ? "" : s.length() > 300 ? s.substring(0, 300) : s;
    }
}
