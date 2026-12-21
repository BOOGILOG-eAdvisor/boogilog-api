package com.boogilog.api.member.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 회원 (ERD users). 비밀번호는 원문 저장 금지, 해시만.
 * 회원가입·로그인 API는 3주차. 지금은 GET /me에서 닉네임(displayName)만 읽는다.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 80)
    private String displayName;

    @Column(nullable = false, length = 20)
    private String role = "STUDENT";

    /** true면 시연용 가상 학생 */
    @Column(nullable = false)
    private boolean synthetic;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public User(String email, String passwordHash, String displayName, boolean synthetic) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.synthetic = synthetic;
    }
}
