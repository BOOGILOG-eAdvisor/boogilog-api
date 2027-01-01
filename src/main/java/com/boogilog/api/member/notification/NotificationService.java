package com.boogilog.api.member.notification;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.member.notification.dto.NotificationListResponse;
import com.boogilog.api.member.notification.dto.NotificationResponse;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository repository;

    /** 다른 기능(질문함·좋아요 등)이 알림을 남길 때 쓴다. 자기 자신에게는 보내지 않는다 */
    @Transactional
    public void notify(Long userId, Long actorId, NotificationKind kind, String content, String link) {
        if (userId == null || Objects.equals(userId, actorId)) {
            return;
        }
        repository.save(new Notification(userId, kind, content, link));
    }

    public NotificationListResponse list(Long userId) {
        return new NotificationListResponse(
                repository.countByUserIdAndReadAtIsNull(userId),
                repository.findTop30ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                        .map(NotificationResponse::from)
                        .toList());
    }

    @Transactional
    public NotificationResponse read(Long userId, Long notificationId) {
        Notification n = repository.findById(notificationId)
                .filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "알림을 찾을 수 없어요"));
        n.markRead();
        return NotificationResponse.from(n);
    }

    @Transactional
    public void readAll(Long userId) {
        repository.findByUserIdAndReadAtIsNull(userId).forEach(Notification::markRead);
    }
}
