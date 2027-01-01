package com.boogilog.api.member.privacy;

/** 항목별 공개 범위 (v2 설정 화면: 전체 / 같은 트랙 / 나만) */
public enum FieldScope {
    ALL,    // 로그인한 학생 모두
    TRACK,  // 1·2트랙이 하나라도 같은 학생
    ME      // 나만
}
