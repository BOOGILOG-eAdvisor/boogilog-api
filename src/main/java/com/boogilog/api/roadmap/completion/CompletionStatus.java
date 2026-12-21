package com.boogilog.api.roadmap.completion;

/** 이수 상태. COMPLETED 만 취득 학점에 들어가고, IN_PROGRESS 는 "이번 학기 신청 학점"으로 따로 센다. */
public enum CompletionStatus {
    COMPLETED,
    IN_PROGRESS,
    FAILED
}
