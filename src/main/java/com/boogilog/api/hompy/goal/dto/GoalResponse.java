package com.boogilog.api.hompy.goal.dto;

import com.boogilog.api.hompy.goal.Goal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * dDay: 마감까지 남은 날 (오늘이면 0, 지났으면 음수, 마감일 없으면 null)
 * done: progress가 100이면 true ("달성")
 */
public record GoalResponse(Long id, String title, LocalDate dueDate, int progress, Long dDay, boolean done) {

    public static GoalResponse from(Goal g, LocalDate today) {
        Long dDay = g.getDueDate() == null ? null : ChronoUnit.DAYS.between(today, g.getDueDate());
        return new GoalResponse(g.getId(), g.getTitle(), g.getDueDate(), g.getProgress(), dDay, g.getProgress() >= 100);
    }
}
