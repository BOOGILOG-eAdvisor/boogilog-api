package com.boogilog.api.roadmap.senior;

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
import org.hibernate.annotations.Immutable;

/**
 * 선배 닉네임을 읽기만 하는 users 테이블 (ERD users). 회원 기능은 윤경 담당(PR 9)이라 여기서는 저장하지 않는다.
 * 같은 테이블을 쓰는 회원 엔티티가 합쳐져도 되게 이름을 다르게 두고, 칸은 ERD 그대로 맞췄다.
 */
@Entity
@Immutable
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeniorUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Getter
    private Long id;
    @Column(nullable = false, unique = true, length = 254)
    private String email;
    @Column(nullable = false)
    private String passwordHash;
    @Column(nullable = false, length = 80)
    @Getter
    private String displayName;
    @Column(nullable = false, length = 20)
    private String role;
    @Column(nullable = false)
    private boolean synthetic;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
