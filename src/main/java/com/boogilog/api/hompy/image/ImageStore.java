package com.boogilog.api.hompy.image;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * 올린 사진을 DB(uploaded_images)에 저장한다. Railway 컨테이너 디스크는 배포할 때 지워져서 DB 볼륨에 둔다.
 * 테이블이 없으면 서버가 켜질 때 만든다 (JPA 엔티티가 아니라 ddl-auto: validate 와 상관없음).
 */
@Slf4j
@Repository
public class ImageStore implements InitializingBean {

    public record Image(long id, long userId, String contentType, byte[] bytes) {}

    private final JdbcTemplate jdbc;

    public ImageStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void afterPropertiesSet() {
        try {
            createTable();
        } catch (RuntimeException e) {
            log.warn("uploaded_images 테이블을 만들지 못했어요: {}", e.getMessage());
        }
    }

    private void createTable() {
        String blob = isMysql() ? "MEDIUMBLOB" : "BLOB";
        jdbc.execute("CREATE TABLE IF NOT EXISTS uploaded_images ("
                + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                + "user_id BIGINT NOT NULL, "
                + "content_type VARCHAR(50) NOT NULL, "
                + "image_data " + blob + " NOT NULL, "
                + "created_at TIMESTAMP NOT NULL)");
    }

    private boolean isMysql() {
        try {
            String name = jdbc.execute((Connection c) -> c.getMetaData().getDatabaseProductName());
            return name != null && name.toLowerCase().contains("mysql");
        } catch (RuntimeException e) {
            log.warn("DB 종류를 확인하지 못했어요: {}", e.getMessage());
            return false;
        }
    }

    public long save(long userId, String contentType, byte[] bytes) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(c -> {
            PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO uploaded_images (user_id, content_type, image_data, created_at) VALUES (?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, contentType);
            ps.setBytes(3, bytes);
            ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keys);
        return keys.getKeyList().isEmpty() ? keys.getKey().longValue()
                : ((Number) keys.getKeyList().get(0).values().iterator().next()).longValue();
    }

    public Optional<Image> find(long id) {
        List<Image> rows = jdbc.query("SELECT id, user_id, content_type, image_data FROM uploaded_images WHERE id = ?",
                (rs, i) -> new Image(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getBytes(4)), id);
        return rows.stream().findFirst();
    }
}
