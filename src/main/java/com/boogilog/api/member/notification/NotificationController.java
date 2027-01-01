package com.boogilog.api.member.notification;

import com.boogilog.api.member.notification.dto.NotificationListResponse;
import com.boogilog.api.member.notification.dto.NotificationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "알림", description = "헤더 알림 (질문·답변·좋아요가 생기면 자동으로 쌓여요)")
@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @Operation(summary = "내 알림", description = "안 읽은 개수 + 최근 30개 (최신순)")
    @GetMapping("/me/notifications")
    public NotificationListResponse list(@RequestHeader("X-User-Id") Long userId) {
        return service.list(userId);
    }

    @Operation(summary = "알림 하나 읽음")
    @PatchMapping("/me/notifications/{notificationId}/read")
    public NotificationResponse read(@RequestHeader("X-User-Id") Long userId, @PathVariable Long notificationId) {
        return service.read(userId, notificationId);
    }

    @Operation(summary = "알림 모두 읽음")
    @PatchMapping("/me/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@RequestHeader("X-User-Id") Long userId) {
        service.readAll(userId);
    }
}
