package com.boogilog.api.roadmap.graduation;

/** graduation_requirements.requirement_key 에 쓰는 값 */
public final class RequirementKey {

    public static final String TOTAL_CREDITS = "TOTAL_CREDITS";
    public static final String GENERAL_CREDITS = "GENERAL_CREDITS";
    public static final String MAJOR_CREDITS = "MAJOR_CREDITS";
    public static final String TRACK_CREDITS = "TRACK_CREDITS";
    public static final String TRACK_FOUNDATION_CREDITS = "TRACK_FOUNDATION_CREDITS";
    public static final String TRACK_REQUIRED_CREDITS = "TRACK_REQUIRED_CREDITS";
    public static final String TRACK_ELECTIVE_CREDITS = "TRACK_ELECTIVE_CREDITS";
    public static final String EXTRA_POINTS = "EXTRA_POINTS";
    public static final String EXTRA_POINTS_PER_SEMESTER = "EXTRA_POINTS_PER_SEMESTER";
    public static final String MAX_CREDITS_PER_SEMESTER = "MAX_CREDITS_PER_SEMESTER";
    /** 직전 학기 평점이 이 값 이상이면 */
    public static final String HONOR_GPA_THRESHOLD = "HONOR_GPA_THRESHOLD";
    /** 이만큼까지 신청 가능 */
    public static final String HONOR_MAX_CREDITS_PER_SEMESTER = "HONOR_MAX_CREDITS_PER_SEMESTER";
    /** 성적우수가 되려면 직전 학기에 취득해야 하는 학점 (F 도 없어야 함) */
    public static final String HONOR_MIN_CREDITS = "HONOR_MIN_CREDITS";
    /**
     * 전기·전필을 기준보다 많이 들은 학점을 전선으로 인정할지. 1 이거나 규칙이 없으면 인정, 0 이면 인정하지 않음.
     * 인정하는 것은 팀 회의 결정이고 학교 문서에서는 아직 못 찾아서, 시드에는 넣지 않고 기본값(인정)으로 둔다.
     */
    public static final String CORE_EXCESS_AS_ELECTIVE = "CORE_EXCESS_AS_ELECTIVE";

    /** 캡스톤디자인이 졸업 필수면 1. 시드에 없으면 입학연도로 정한다 (Capstone) */
    public static final String CAPSTONE_REQUIRED = "CAPSTONE_REQUIRED";

    /** 융합전공Ⅰ = 1·2트랙 각각 39학점 */
    public static final String DOUBLE_TRACK = "융합전공Ⅰ";

    /** 심화전공 = 학과·전공 하나만 78학점 */
    public static final String SINGLE_MAJOR = "심화전공";

    private RequirementKey() {
    }
}
