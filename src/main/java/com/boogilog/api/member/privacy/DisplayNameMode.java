package com.boogilog.api.member.privacy;

/** 다른 학생에게 보이는 이름 (v2 설정 화면: 실명 / 별명 / 익명) */
public enum DisplayNameMode {
    REAL,  // 실명 (users.display_name)
    NICK,  // 별명 (student_profiles.nickname, 없으면 실명)
    ANON   // 익명 ("25학번 웹공학 부기"처럼)
}
