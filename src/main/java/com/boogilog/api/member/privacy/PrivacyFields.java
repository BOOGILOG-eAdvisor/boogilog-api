package com.boogilog.api.member.privacy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 항목별 공개 설정(user_privacy_settings.field_visibility, JSON)을 읽고 쓴다.
 * 값이 평평한 {"키": "ALL|TRACK|ME"} 모양이라 JSON 라이브러리 없이 처리한다.
 */
public final class PrivacyFields {

    public static final String STUDENT_NUMBER = "student_number";
    public static final String TRACK = "track";
    public static final String ROADMAP = "roadmap";
    public static final String GRADE = "grade";
    public static final String PROGRAM_POINTS = "program_points";
    public static final String GOAL = "goal";
    public static final String POST = "post";
    /** 부기홈 자체를 누구에게 보여 줄지 (ALL = 전체 공개, TRACK = 같은 트랙만). 나만 보기는 visibility=PRIVATE */
    public static final String HOME = "home";

    public static final List<String> KEYS = List.of(STUDENT_NUMBER, TRACK, ROADMAP, GRADE, PROGRAM_POINTS, GOAL, POST, HOME);

    private static final Pattern ENTRY = Pattern.compile("\"([a-z_]+)\"\\s*:\\s*\"([A-Z]+)\"");

    private PrivacyFields() {
    }

    /** 저장된 값이 없는 키는 기본값으로 채운다. 성적은 항상 나만 (설정과 상관없이) */
    public static Map<String, FieldScope> read(String json, PrivacySetting legacy) {
        Map<String, FieldScope> scopes = new LinkedHashMap<>();
        scopes.put(STUDENT_NUMBER, legacy.isShowStudentNumber() ? FieldScope.ALL : FieldScope.ME);
        scopes.put(TRACK, FieldScope.ALL);
        scopes.put(ROADMAP, FieldScope.ALL);
        scopes.put(GRADE, FieldScope.ME);
        scopes.put(PROGRAM_POINTS, legacy.isShowProgramPoints() ? FieldScope.ALL : FieldScope.ME);
        scopes.put(GOAL, FieldScope.ALL);
        scopes.put(POST, FieldScope.ALL);
        scopes.put(HOME, FieldScope.ALL);
        if (json != null) {
            // H2에서는 JSON 칸이 따옴표로 한 번 더 감싸져 나올 수 있어서 \" 를 풀고 읽는다
            Matcher m = ENTRY.matcher(json.replace("\\\"", "\""));
            while (m.find()) {
                if (scopes.containsKey(m.group(1))) {
                    try {
                        scopes.put(m.group(1), FieldScope.valueOf(m.group(2)));
                    } catch (IllegalArgumentException ignored) {
                        // 모르는 값은 기본값 그대로
                    }
                }
            }
        }
        scopes.put(GRADE, FieldScope.ME);
        return scopes;
    }

    public static String write(Map<String, FieldScope> scopes) {
        StringBuilder sb = new StringBuilder("{");
        for (String key : KEYS) {
            FieldScope scope = scopes.get(key);
            if (scope == null) {
                continue;
            }
            if (sb.length() > 1) {
                sb.append(", ");
            }
            sb.append('"').append(key).append("\": \"").append(scope.name()).append('"');
        }
        return sb.append('}').toString();
    }
}
