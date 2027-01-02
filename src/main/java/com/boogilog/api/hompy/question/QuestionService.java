package com.boogilog.api.hompy.question;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.home.HomeAccess;
import com.boogilog.api.hompy.question.dto.AnswerRequest;
import com.boogilog.api.hompy.question.dto.QuestionListResponse;
import com.boogilog.api.hompy.question.dto.QuestionRequest;
import com.boogilog.api.hompy.question.dto.QuestionResponse;
import com.boogilog.api.member.notification.NotificationKind;
import com.boogilog.api.member.notification.NotificationService;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionService {

    private final QuestionRepository repository;
    private final HomeAccess homeAccess;
    private final MemberUserRepository userRepository;
    private final NotificationService notificationService;

    /**
     * 주인: 숨기지 않은 질문 전부 (status=OPEN 답변 전 / ANSWERED 답변함 / 없으면 전부)
     * 다른 사람: 답변 달린 질문 + 내가 한 질문
     */
    public QuestionListResponse list(Long ownerId, Long viewerId, String status) {
        homeAccess.checkHome(ownerId, viewerId);
        boolean isOwner = Objects.equals(ownerId, viewerId);
        List<QuestionResponse> items = repository.findByOwnerUserIdAndHiddenFalseOrderByCreatedAtDesc(ownerId).stream()
                .filter(q -> isOwner || q.isAnswered() || Objects.equals(q.getAuthorUserId(), viewerId))
                .filter(q -> status == null || status.isBlank()
                        || ("OPEN".equalsIgnoreCase(status) && !q.isAnswered())
                        || ("ANSWERED".equalsIgnoreCase(status) && q.isAnswered()))
                .map(q -> toResponse(q, viewerId))
                .toList();
        long open = isOwner ? repository.countByOwnerUserIdAndHiddenFalseAndAnswerIsNull(ownerId) : 0;
        return new QuestionListResponse(open, items);
    }

    /** 질문하기. 내 부기홈에는 못 한다. 주인에게 알림 */
    @Transactional
    public QuestionResponse ask(Long ownerId, Long authorId, QuestionRequest request) {
        if (Objects.equals(ownerId, authorId)) {
            throw ApiException.invalid("내 부기홈에는 질문할 수 없어요");
        }
        homeAccess.checkHome(ownerId, authorId);
        Question q = repository.save(new Question(ownerId, authorId, Boolean.TRUE.equals(request.anonymous()),
                request.content().trim()));
        notificationService.notify(ownerId, authorId, NotificationKind.QUESTION,
                "새 질문: \"" + shorten(q.getContent()) + "\"", "/v2/home");
        return toResponse(q, authorId);
    }

    /** 답변 (주인만). 답을 다시 보내면 고쳐진다. 질문한 사람에게 알림 */
    @Transactional
    public QuestionResponse answer(Long ownerId, Long questionId, AnswerRequest request) {
        Question q = findMine(ownerId, questionId);
        q.answer(request.answer().trim());
        notificationService.notify(q.getAuthorUserId(), ownerId, NotificationKind.QUESTION,
                publicName(ownerId, null) + "님이 답변했어요: \"" + shorten(q.getContent()) + "\"",
                "/v2/home/senior?userId=" + ownerId);
        return toResponse(q, ownerId);
    }

    /** 숨기기 (주인만). 숨긴 질문은 누구에게도 안 보인다 */
    @Transactional
    public void hide(Long ownerId, Long questionId) {
        findMine(ownerId, questionId).hide();
    }

    private Question findMine(Long ownerId, Long questionId) {
        Question q = repository.findById(questionId)
                .orElseThrow(() -> ApiException.notFound("QUESTION_NOT_FOUND", "질문을 찾을 수 없어요"));
        if (!q.getOwnerUserId().equals(ownerId)) {
            throw ApiException.forbidden("내 부기홈에 온 질문만 답하거나 숨길 수 있어요");
        }
        return q;
    }

    private QuestionResponse toResponse(Question q, Long viewerId) {
        return new QuestionResponse(
                q.getId(),
                q.getContent(),
                q.isAnonymous(),
                q.isAnonymous() ? "익명" : publicName(q.getAuthorUserId(), viewerId),
                q.isAnonymous() ? null : q.getAuthorUserId(),
                q.getAnswer(),
                q.isAnswered(),
                Objects.equals(q.getAuthorUserId(), viewerId),
                q.getAnsweredAt(),
                q.getCreatedAt());
    }

    /** 보는 사람에게 보일 이름 (실명 비공개면 별명) */
    private String publicName(Long userId, Long viewerId) {
        String n = homeAccess.displayName(homeAccess.privacyOf(userId), userId, viewerId);
        return n == null ? "부기" : n;
    }

    private String name(Long userId) {
        return userRepository.findById(userId).map(User::getDisplayName).orElse("부기");
    }

    private static String shorten(String text) {
        return text.length() > 30 ? text.substring(0, 30) + "…" : text;
    }
}
