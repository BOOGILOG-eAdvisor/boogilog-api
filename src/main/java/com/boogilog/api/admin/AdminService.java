package com.boogilog.api.admin;

import com.boogilog.api.admin.dto.AdminStatsResponse;
import com.boogilog.api.admin.dto.AdminStatsResponse.Combo;
import com.boogilog.api.admin.dto.AdminStatsResponse.Kpis;
import com.boogilog.api.admin.dto.AdminStatsResponse.RecommendedRoadmap;
import com.boogilog.api.admin.dto.AdminStatsResponse.TopCourse;
import com.boogilog.api.common.ApiException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 관리자 통계. 여러 테이블을 세는 집계라 JPA 대신 SQL(JdbcTemplate)로 바로 센다 (H2·MySQL 둘 다 되는 문법만 사용).
 * 관리자: users.role = 'ADMIN' 이거나 이메일이 ADMIN_EMAILS(쉼표 목록)에 있는 계정.
 */
@Service
public class AdminService {

    static final int COMBO_LIMIT = 5;
    static final int COURSE_LIMIT = 5;
    static final int ROADMAP_LIMIT = 10;
    static final Set<String> ACTIVITY_TYPES =
            Set.of("TRACK_COMBO_VIEW", "TRACK_RECOMMENDATION_VIEW", "ROADMAP_VIEW", "MINIHOME_VISIT");

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Set<String> adminEmails;

    public AdminService(JdbcTemplate jdbc, Clock clock, @Value("${boogilog.admin.emails:}") String adminEmails) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.adminEmails = Arrays.stream(adminEmails.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    public void requireAdmin(Long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT email, role FROM users WHERE id = ?", userId);
        if (rows.isEmpty()) {
            throw ApiException.forbidden("관리자만 볼 수 있어요");
        }
        String role = String.valueOf(rows.get(0).get("role"));
        String email = String.valueOf(rows.get(0).get("email")).toLowerCase(Locale.ROOT);
        if (!"ADMIN".equals(role) && !adminEmails.contains(email)) {
            throw ApiException.forbidden("관리자만 볼 수 있어요");
        }
    }

    public AdminStatsResponse stats(Long adminId, AdminRange range) {
        requireAdmin(adminId);
        LocalDate today = LocalDate.now(clock);
        LocalDate since = range.since(today);
        LocalDate prev = range.previousSince(today);
        return new AdminStatsResponse(range.name(), since, kpis(since, prev), combos(since), topCourses(since), roadmaps());
    }

    // ---------------------------------------------------------------- KPI

    private Kpis kpis(LocalDate since, LocalDate prev) {
        long total = count("SELECT COUNT(*) FROM users WHERE role = 'STUDENT'");
        long students = countSince("SELECT COUNT(*) FROM users WHERE role = 'STUDENT'", "created_at", since);
        long roadmapStudents = countSince("SELECT COUNT(DISTINCT user_id) FROM roadmaps WHERE 1 = 1", "created_at", since);
        long forks = countSince("SELECT COUNT(*) FROM roadmap_forks WHERE 1 = 1", "created_at", since);
        Long forksPrev = prev == null ? null : count(
                "SELECT COUNT(*) FROM roadmap_forks WHERE created_at >= ? AND created_at < ?", ts(prev), ts(since));
        long posts = countSince("SELECT COUNT(*) FROM posts WHERE 1 = 1", "created_at", since);
        long summarized = countSince("SELECT COUNT(*) FROM posts WHERE ai_status = 'DONE'", "created_at", since);
        return new Kpis(students, total, roadmapStudents, percent(roadmapStudents, total),
                forks, forksPrev, posts, percent(summarized, posts));
    }

    // ---------------------------------------------------------------- 트랙 조합

    /** 둘러본 조합(활동 기록)과 실제 선택(student_tracks)을 같은 조합끼리 합친다. 순서가 바뀐 조합(A×B, B×A)은 같은 것으로 본다 */
    private List<Combo> combos(LocalDate since) {
        Map<String, String> names = unitNames();
        Map<String, String> idsByName = new HashMap<>();  // 화면이 트랙 이름으로 보낸 기록도 받는다 (예: 웹공학+빅데이터)
        names.forEach((id, name) -> idsByName.putIfAbsent(name, id));
        Map<String, long[]> counts = new HashMap<>();   // key → [viewed, chosen]
        Map<String, String[]> order = new HashMap<>();  // key → 화면에 보여 줄 순서 [1트랙, 2트랙]

        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT t1.academic_unit_id a, t2.academic_unit_id b, COUNT(*) n FROM student_tracks t1 "
                        + "JOIN student_tracks t2 ON t2.user_id = t1.user_id AND t2.track_slot = 2 "
                        + "JOIN users u ON u.id = t1.user_id AND u.role = 'STUDENT' "
                        + "WHERE t1.track_slot = 1 GROUP BY t1.academic_unit_id, t2.academic_unit_id")) {
            String a = str(r, "a");
            String b = str(r, "b");
            String key = key(a, b);
            counts.computeIfAbsent(key, k -> new long[2])[1] += num(r, "n");
            order.put(key, new String[] {a, b});
        }

        List<Object> args = new ArrayList<>();
        String sql = "SELECT entity_id e, COUNT(DISTINCT COALESCE(CAST(user_id AS CHAR(20)), session_key)) n "
                + "FROM activity_events WHERE event_type = 'TRACK_COMBO_VIEW' AND entity_id IS NOT NULL";
        if (since != null) {
            sql += " AND occurred_at >= ?";
            args.add(ts(since));
        }
        sql += " GROUP BY entity_id";
        for (Map<String, Object> r : jdbc.queryForList(sql, args.toArray())) {
            String[] ab = str(r, "e").split("\\+");
            if (ab.length != 2) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                ab[i] = names.containsKey(ab[i]) ? ab[i] : idsByName.get(ab[i].trim());
            }
            if (ab[0] == null || ab[1] == null) {
                continue;
            }
            String key = key(ab[0], ab[1]);
            counts.computeIfAbsent(key, k -> new long[2])[0] += num(r, "n");
            order.putIfAbsent(key, ab);
        }

        return counts.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, long[]> e) -> -(e.getValue()[0] + e.getValue()[1]))
                        .thenComparing(Map.Entry::getKey))
                .limit(COMBO_LIMIT)
                .map(e -> {
                    String[] ab = order.get(e.getKey());
                    return new Combo(ab[0], names.get(ab[0]), ab[1], names.get(ab[1]), e.getValue()[0], e.getValue()[1]);
                })
                .toList();
    }

    // ---------------------------------------------------------------- 과목

    private List<TopCourse> topCourses(LocalDate since) {
        List<Object> args = new ArrayList<>();
        String sql = "SELECT b.course_code c, MAX(cc.course_name) name, COUNT(DISTINCT r.user_id) n "
                + "FROM roadmap_blocks b JOIN roadmaps r ON r.id = b.roadmap_id "
                + "JOIN course_catalog cc ON cc.course_code = b.course_code "
                + "WHERE b.block_type = 'COURSE'";
        if (since != null) {
            sql += " AND r.created_at >= ?";
            args.add(ts(since));
        }
        sql += " GROUP BY b.course_code ORDER BY n DESC, c LIMIT " + COURSE_LIMIT;
        List<TopCourse> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql, args.toArray())) {
            out.add(new TopCourse(out.size() + 1, str(r, "c"), str(r, "name"), num(r, "n")));
        }
        return out;
    }

    // ---------------------------------------------------------------- 추천 로드맵

    private List<RecommendedRoadmap> roadmaps() {
        Map<Long, List<String>> tracks = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT st.user_id u, au.unit_name name FROM student_tracks st "
                        + "JOIN academic_units au ON au.unit_id = st.academic_unit_id ORDER BY st.user_id, st.track_slot")) {
            tracks.computeIfAbsent(num(r, "u"), k -> new ArrayList<>()).add(str(r, "name"));
        }
        Map<Long, String> badges = new HashMap<>();
        try {
            for (Map<String, Object> r : jdbc.queryForList("SELECT roadmap_id id, badge FROM roadmap_badges")) {
                badges.put(num(r, "id"), str(r, "badge"));
            }
        } catch (RuntimeException e) {
            // 테이블이 아직 없으면 표시 없음으로 둔다 (AdminSchema 참고)
        }
        List<RecommendedRoadmap> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT r.id id, r.user_id u, MAX(us.display_name) name, MAX(p.desired_career) career, COUNT(f.id) forks "
                        + "FROM roadmaps r JOIN users us ON us.id = r.user_id AND us.role = 'STUDENT' "
                        + "LEFT JOIN student_profiles p ON p.user_id = r.user_id "
                        + "LEFT JOIN roadmap_forks f ON f.source_roadmap_id = r.id "
                        + "WHERE r.is_primary = TRUE GROUP BY r.id, r.user_id "
                        + "ORDER BY forks DESC, r.id LIMIT " + ROADMAP_LIMIT)) {
            long id = num(r, "id");
            long user = num(r, "u");
            out.add(new RecommendedRoadmap(id, user, str(r, "name"), str(r, "career"),
                    tracks.getOrDefault(user, List.of()), num(r, "forks"),
                    badges.getOrDefault(id, RoadmapBadge.NONE.name())));
        }
        return out;
    }

    public RoadmapBadge setBadge(Long adminId, Long roadmapId, RoadmapBadge badge) {
        requireAdmin(adminId);
        if (count("SELECT COUNT(*) FROM roadmaps WHERE id = ?", roadmapId) == 0) {
            throw ApiException.notFound("ROADMAP_NOT_FOUND", "로드맵이 없어요");
        }
        try {
            jdbc.update("DELETE FROM roadmap_badges WHERE roadmap_id = ?", roadmapId);
            if (badge != RoadmapBadge.NONE) {
                jdbc.update("INSERT INTO roadmap_badges (roadmap_id, badge, updated_by, updated_at) VALUES (?, ?, ?, ?)",
                        roadmapId, badge.name(), adminId, Timestamp.valueOf(LocalDateTime.now(clock)));
            }
        } catch (org.springframework.dao.DataAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BADGE_TABLE_MISSING",
                    "roadmap_badges 테이블이 없어요 (boogilog-data 10_admin.sql 실행 필요)");
        }
        return badge;
    }

    // ---------------------------------------------------------------- CSV

    public String csv(Long adminId, AdminRange range) {
        AdminStatsResponse s = stats(adminId, range);
        StringBuilder b = new StringBuilder("\uFEFF");  // 엑셀에서 한글 안 깨지게
        b.append("구분,항목,값1,값2\n");
        Kpis k = s.kpis();
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("가입 학생", k.students() + "," + k.totalStudents());
        kpi.put("로드맵 작성 학생", k.roadmapStudents() + "," + k.roadmapRate() + "%");
        kpi.put("선배 로드맵 가져가기", k.forks() + "," + (k.forksPrevious() == null ? "" : k.forksPrevious()));
        kpi.put("게시글", k.posts() + "," + k.aiSummaryRate() + "%");
        kpi.forEach((name, v) -> b.append("KPI,").append(cell(name)).append(',').append(v).append('\n'));
        for (Combo c : s.combos()) {
            b.append("트랙 조합,").append(cell(c.track1() + " × " + c.track2())).append(',')
                    .append(c.viewed()).append(',').append(c.chosen()).append('\n');
        }
        for (TopCourse c : s.topCourses()) {
            b.append("많이 넣은 과목,").append(cell(c.courseName())).append(',').append(c.students()).append(",\n");
        }
        for (RecommendedRoadmap r : s.roadmaps()) {
            b.append("추천 로드맵,").append(cell(r.ownerName() + " · " + String.join(" × ", r.tracks()))).append(',')
                    .append(r.forks()).append(',').append(r.badge()).append('\n');
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- 사용 기록

    public void record(Long userId, String eventType, String entityType, String entityId) {
        if (!ACTIVITY_TYPES.contains(eventType)) {
            throw ApiException.invalid("기록할 수 없는 eventType 이에요: " + eventType);
        }
        jdbc.update("INSERT INTO activity_events (user_id, event_type, entity_type, entity_id, occurred_at) "
                + "VALUES (?, ?, ?, ?, ?)", userId, eventType, entityType, entityId, Timestamp.valueOf(LocalDateTime.now(clock)));
    }

    // ---------------------------------------------------------------- 도우미

    private Map<String, String> unitNames() {
        Map<String, String> m = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList("SELECT unit_id id, unit_name name FROM academic_units")) {
            m.put(str(r, "id"), str(r, "name"));
        }
        return m;
    }

    private long countSince(String sql, String column, LocalDate since) {
        return since == null ? count(sql) : count(sql + " AND " + column + " >= ?", ts(since));
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static String key(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "+" + b : b + "+" + a;
    }

    private static Timestamp ts(LocalDate d) {
        return Timestamp.valueOf(d.atStartOfDay());
    }

    private static int percent(long part, long whole) {
        return whole == 0 ? 0 : (int) Math.round(part * 100.0 / whole);
    }

    private static String str(Map<String, Object> r, String k) {
        Object v = value(r, k);
        return v == null ? null : v.toString();
    }

    private static long num(Map<String, Object> r, String k) {
        Object v = value(r, k);
        return v == null ? 0 : ((Number) v).longValue();
    }

    /** H2 는 열 이름을 대문자로 돌려줘서 대소문자 상관없이 찾는다 */
    private static Object value(Map<String, Object> r, String k) {
        if (r.containsKey(k)) {
            return r.get(k);
        }
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey().equalsIgnoreCase(k)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static String cell(String s) {
        String v = s == null ? "" : s;
        return v.contains(",") || v.contains("\"") ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }
}
