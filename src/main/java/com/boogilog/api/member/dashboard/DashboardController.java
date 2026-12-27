package com.boogilog.api.member.dashboard;

import com.boogilog.api.member.dashboard.dto.DashboardResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 정보")
@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "메인 화면 블록",
            description = "내 기본 정보 + 학업 현황 요약 + 비교과 알림(남은 포인트, 관심사에 맞는 비교과 3개) + 선배 찾기 3명. "
                    + "프로필이 없으면 academic은 null이고 notes에 이유가 나와요")
    @GetMapping("/me/dashboard")
    public DashboardResponse dashboard(@RequestHeader("X-User-Id") Long userId) {
        return dashboardService.dashboard(userId);
    }
}
