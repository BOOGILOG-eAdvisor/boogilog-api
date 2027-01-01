package com.boogilog.api.hompy.home;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 부기홈 소개글·BGM·별명. student_profiles 테이블의 v2 칸만 읽고 쓴다
 * (학적 정보 칸은 예린 StudentProfile이 관리). 프로필 행이 있어야 저장할 수 있다.
 */
@Entity(name = "HomeIntro")
@Table(name = "student_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HomeIntro {

    @Id
    private Long userId;

    @Column(columnDefinition = "TEXT")
    private String intro;

    @Column(length = 100)
    private String bgmTitle;

    @Column(length = 500)
    private String bgmUrl;

    /** 별명 (공개 설정에서 이름을 '별명'으로 고르면 이게 보임) */
    @Column(length = 30)
    private String nickname;

    /** null이면 그대로, ""이면 지운다 */
    public void update(String intro, String bgmTitle, String bgmUrl, String nickname) {
        if (intro != null) {
            this.intro = blankToNull(intro);
        }
        if (bgmTitle != null) {
            this.bgmTitle = blankToNull(bgmTitle);
        }
        if (bgmUrl != null) {
            this.bgmUrl = blankToNull(bgmUrl);
        }
        if (nickname != null) {
            this.nickname = blankToNull(nickname);
        }
    }

    private static String blankToNull(String v) {
        return v.isBlank() ? null : v.trim();
    }
}
