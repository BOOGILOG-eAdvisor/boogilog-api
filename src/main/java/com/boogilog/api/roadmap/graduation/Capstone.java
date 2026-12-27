package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 캡스톤디자인은 졸업 필수 (17학번부터). 두 트랙 중 한 곳의 전필 캡스톤디자인 하나만 들으면 된다.
 * 전필 15학점을 채웠어도 캡스톤이 빠지면 졸업할 수 없다.
 *
 * 출처: 컴퓨터공학부 공지 https://hansung.ac.kr/bbs/CSE/1974/223781/artclView.do + 팀 확인(12/27).
 * 기업연계 SW캡스톤디자인처럼 전필이 아닌 캡스톤은 인정하지 않는다 (같은 공지).
 * 교육과정 전필에 캡스톤디자인이 없는 트랙(한국어교육 등)만 고른 학생은 검사하지 않는다.
 */
public final class Capstone {

    static final int FROM_ADMISSION_YEAR = 2017;

    private Capstone() {
    }

    public static boolean isCapstone(CurriculumCourse cc) {
        return "전필".equals(cc.getCompletionCategory()) && cc.getReportedCourseName().contains("캡스톤");
    }

    /** 이 과목들(taken) 중 캡스톤이 없으면 고를 수 있는 캡스톤 이름들. 문제가 없으면 빈 목록 */
    public static List<String> missing(List<TrackCurriculum> tracks, Set<String> taken, GraduationRuleSet rules) {
        if (!rules.capstoneRequired()) {
            return List.of();
        }
        List<CurriculumCourse> capstones = tracks.stream().map(t -> t.byCode().values()).flatMap(Collection::stream)
                .filter(Capstone::isCapstone).toList();
        return capstones.stream().anyMatch(cc -> taken.contains(cc.getCourseCode())) ? List.of()
                : capstones.stream().map(CurriculumCourse::getReportedCourseName).distinct().toList();
    }
}
