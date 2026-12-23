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

    /** 융합전공Ⅰ = 1·2트랙 각각 39학점 */
    public static final String DOUBLE_TRACK = "융합전공Ⅰ";

    /** 심화전공 = 학과·전공 하나만 78학점 */
    public static final String SINGLE_MAJOR = "심화전공";

    private RequirementKey() {
    }
}
