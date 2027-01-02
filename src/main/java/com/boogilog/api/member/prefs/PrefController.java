package com.boogilog.api.member.prefs;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.home.HomeAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 화면 선택값(관심 저장, 포트폴리오 고른 항목, 3D 방 배치 등)을 계정에 저장한다. 값은 JSON 문자열 그대로.
 * 테이블(user_prefs)은 서버가 켜질 때 만든다 (JPA 엔티티가 아니라 ddl-auto: validate 와 상관없음).
 */
@Slf4j
@Tag(name = "화면 설정 저장")
@RestController
public class PrefController implements InitializingBean {

    static final Set<String> KEYS = Set.of("programs", "portfolio", "external-saved", "room3d", "room3d-thumb", "certs");
    /** 남의 부기홈에서 볼 수 있는 값 */
    static final Set<String> PUBLIC_KEYS = Set.of("room3d", "room3d-thumb");
    static final int MAX_CHARS = 60_000;

    private final JdbcTemplate jdbc;
    private final HomeAccess homeAccess;

    public PrefController(JdbcTemplate jdbc, HomeAccess homeAccess) {
        this.jdbc = jdbc;
        this.homeAccess = homeAccess;
    }

    @Override
    public void afterPropertiesSet() {
        try {
            String text = isMysql() ? "MEDIUMTEXT" : "CLOB";
            jdbc.execute("CREATE TABLE IF NOT EXISTS user_prefs ("
                    + "user_id BIGINT NOT NULL, pref_key VARCHAR(40) NOT NULL, pref_value " + text + " NOT NULL, "
                    + "updated_at TIMESTAMP NOT NULL, PRIMARY KEY (user_id, pref_key))");
        } catch (RuntimeException e) {
            log.warn("user_prefs 테이블을 만들지 못했어요: {}", e.getMessage());
        }
    }

    private boolean isMysql() {
        try {
            String name = jdbc.execute((Connection c) -> c.getMetaData().getDatabaseProductName());
            return name != null && name.toLowerCase().contains("mysql");
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Operation(summary = "내 화면 설정 읽기", description = "저장한 적 없으면 204")
    @GetMapping("/me/prefs/{key}")
    public ResponseEntity<String> get(@RequestHeader("X-User-Id") Long userId, @PathVariable String key) {
        return read(userId, check(key));
    }

    @Operation(summary = "내 화면 설정 저장", description = "JSON 그대로 저장 (6만 자까지)")
    @PutMapping(value = "/me/prefs/{key}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> put(@RequestHeader("X-User-Id") Long userId, @PathVariable String key,
                                    @RequestBody String value) {
        check(key);
        if (value == null || value.isBlank() || value.length() > MAX_CHARS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PREF_TOO_LARGE", "저장할 값이 비었거나 너무 커요");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        int n = jdbc.update("UPDATE user_prefs SET pref_value = ?, updated_at = ? WHERE user_id = ? AND pref_key = ?",
                value, now, userId, key);
        if (n == 0) {
            jdbc.update("INSERT INTO user_prefs (user_id, pref_key, pref_value, updated_at) VALUES (?, ?, ?, ?)",
                    userId, key, value, now);
        }
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "남의 부기홈 설정 읽기 (3D 방 배치)", description = "부기홈을 볼 수 있을 때만")
    @GetMapping("/users/{ownerId}/prefs/{key}")
    public ResponseEntity<String> getPublic(@RequestHeader(value = "X-User-Id", required = false) Long viewerId,
                                            @PathVariable Long ownerId, @PathVariable String key) {
        if (!PUBLIC_KEYS.contains(key)) {
            throw ApiException.notFound("PREF_NOT_FOUND", "볼 수 없는 설정이에요");
        }
        if (!homeAccess.canViewHome(ownerId, viewerId)) {
            throw ApiException.forbidden("공개하지 않은 부기홈이에요");
        }
        return read(ownerId, key);
    }

    private ResponseEntity<String> read(Long userId, String key) {
        List<String> rows = jdbc.queryForList("SELECT pref_value FROM user_prefs WHERE user_id = ? AND pref_key = ?",
                String.class, userId, key);
        return rows.isEmpty() ? ResponseEntity.noContent().build()
                : ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(rows.get(0));
    }

    private static String check(String key) {
        if (!KEYS.contains(key)) {
            throw ApiException.notFound("PREF_NOT_FOUND", "저장할 수 없는 설정이에요");
        }
        return key;
    }
}
