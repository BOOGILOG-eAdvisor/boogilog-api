package com.boogilog.api.member.notification;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 헤더 알림 종류 (data 07 notifications.kind) */
@Getter
@RequiredArgsConstructor
public enum NotificationKind {
    PROGRAM("비교과"),
    QUESTION("질문함"),
    GOAL("목표"),
    CALENDAR("학사일정"),
    LIKE("좋아요");

    private final String label;
}
