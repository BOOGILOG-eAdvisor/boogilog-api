package com.boogilog.api.hompy.goal;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.goal.dto.GoalRequest;
import com.boogilog.api.hompy.goal.dto.GoalResponse;
import com.boogilog.api.hompy.goal.dto.GoalUpdateRequest;
import com.boogilog.api.hompy.home.HomeAccess;
import com.boogilog.api.member.privacy.PrivacyFields;
import com.boogilog.api.member.privacy.PrivacySetting;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GoalService {

    private static final int MAX_GOALS = 10;

    private final GoalRepository repository;
    private final HomeAccess homeAccess;

    /** 주인은 항상, 다른 사람은 공개 설정의 '목표' 항목이 허락할 때만 (아니면 빈 배열) */
    public List<GoalResponse> list(Long ownerId, Long viewerId) {
        PrivacySetting privacy = homeAccess.checkHome(ownerId, viewerId);
        if (!homeAccess.canSee(privacy, ownerId, viewerId, PrivacyFields.GOAL)) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        return repository.findByUserIdOrderByIdAsc(ownerId).stream().map(g -> GoalResponse.from(g, today)).toList();
    }

    @Transactional
    public GoalResponse create(Long userId, GoalRequest request) {
        if (repository.findByUserIdOrderByIdAsc(userId).size() >= MAX_GOALS) {
            throw ApiException.invalid("목표는 " + MAX_GOALS + "개까지 만들 수 있어요");
        }
        Goal goal = repository.save(new Goal(userId, request.title().trim(), request.dueDate(), request.progress()));
        return GoalResponse.from(goal, LocalDate.now());
    }

    @Transactional
    public GoalResponse update(Long userId, Long goalId, GoalUpdateRequest request) {
        Goal goal = findMine(userId, goalId);
        goal.update(request.title() == null ? null : request.title().trim(), request.dueDate(),
                Boolean.TRUE.equals(request.clearDueDate()), request.progress());
        return GoalResponse.from(goal, LocalDate.now());
    }

    @Transactional
    public void delete(Long userId, Long goalId) {
        repository.delete(findMine(userId, goalId));
    }

    private Goal findMine(Long userId, Long goalId) {
        Goal goal = repository.findById(goalId)
                .orElseThrow(() -> ApiException.notFound("GOAL_NOT_FOUND", "목표를 찾을 수 없어요"));
        if (!goal.getUserId().equals(userId)) {
            throw ApiException.forbidden("내 목표만 바꿀 수 있어요");
        }
        return goal;
    }
}
