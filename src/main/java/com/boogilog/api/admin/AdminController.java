package com.boogilog.api.admin;

import com.boogilog.api.admin.dto.ActivityRequest;
import com.boogilog.api.admin.dto.AdminStatsResponse;
import com.boogilog.api.admin.dto.BadgeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자")
@RestController
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @Operation(summary = "관리자 대시보드",
            description = "range: MONTH(이번 달) / SEMESTER(이번 학기, 기본) / ALL(전체). 관리자 계정만 (아니면 403)")
    @GetMapping("/admin/stats")
    public AdminStatsResponse stats(@RequestHeader("X-User-Id") Long userId,
                                    @RequestParam(defaultValue = "SEMESTER") AdminRange range) {
        return adminService.stats(userId, range);
    }

    @Operation(summary = "관리자 대시보드 CSV", description = "엑셀로 열 수 있는 CSV (UTF-8 BOM)")
    @GetMapping("/admin/stats.csv")
    public ResponseEntity<byte[]> csv(@RequestHeader("X-User-Id") Long userId,
                                      @RequestParam(defaultValue = "SEMESTER") AdminRange range) {
        byte[] body = adminService.csv(userId, range).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"boogilog-admin-" + range.name().toLowerCase() + ".csv\"")
                .body(body);
    }

    @Operation(summary = "추천 로드맵 표시", description = "badge: NONE / ALUMNI(우수 졸업생) / PROFESSOR(교수 추천)")
    @PutMapping("/admin/roadmaps/{roadmapId}/badge")
    public Map<String, Object> badge(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId,
                                     @Valid @RequestBody BadgeRequest request) {
        return Map.of("roadmapId", roadmapId, "badge", adminService.setBadge(userId, roadmapId, request.badge()).name());
    }

    @Operation(summary = "화면 사용 기록",
            description = "관리자 통계용. 트랙 조합을 둘러볼 때 eventType=TRACK_COMBO_VIEW, entityId=\"T038+T036\" 처럼 보낸다")
    @PostMapping("/me/activity")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activity(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody ActivityRequest request) {
        adminService.record(userId, request.eventType(), request.entityType(), request.entityId());
    }
}
