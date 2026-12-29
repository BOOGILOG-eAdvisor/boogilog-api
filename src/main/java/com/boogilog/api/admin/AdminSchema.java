package com.boogilog.api.admin;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 관리자 기능이 쓰는 테이블 2개를 없으면 만든다.
 * - roadmap_badges: 추천 로드맵 표시 (새 테이블)
 * - activity_events: MySQL 에는 01_schema.sql 로 이미 있음. H2(로컬)에는 엔티티가 없어서 여기서 만든다
 * JPA 엔티티로 안 만든 이유: MySQL 프로필이 ddl-auto: validate 라서, DB에 테이블이 먼저 없으면 서버가 안 켜진다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSchema {

    private final JdbcTemplate jdbc;

    @PostConstruct
    void create() {
        run("CREATE TABLE IF NOT EXISTS roadmap_badges ("
                + "roadmap_id BIGINT PRIMARY KEY, badge VARCHAR(20) NOT NULL, updated_by BIGINT, updated_at TIMESTAMP)");
        run("CREATE TABLE IF NOT EXISTS activity_events ("
                + "id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT, session_key VARCHAR(64), "
                + "event_type VARCHAR(60) NOT NULL, entity_type VARCHAR(50), entity_id VARCHAR(64), "
                + "metadata VARCHAR(2000), occurred_at TIMESTAMP NOT NULL)");
    }

    private void run(String sql) {
        try {
            jdbc.execute(sql);
        } catch (RuntimeException e) {
            log.warn("관리자 테이블 준비 실패 (DB 권한 확인): {}", e.getMessage());
        }
    }
}
