package com.boogilog.api.member.notification.dto;

import java.util.List;

/** 헤더 알림: 안 읽은 개수(빨간 점) + 최근 30개 */
public record NotificationListResponse(long unreadCount, List<NotificationResponse> items) {
}
