package com.boogilog.api.member.notification.dto;

import com.boogilog.api.member.notification.Notification;
import java.time.LocalDateTime;

/** kindLabel: 비교과 / 질문함 / 목표 / 학사일정 / 좋아요 */
public record NotificationResponse(
        Long id,
        String kind,
        String kindLabel,
        String content,
        String link,
        boolean read,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getKind().name(), n.getKind().getLabel(),
                n.getContent(), n.getLink(), n.getReadAt() != null, n.getCreatedAt());
    }
}
