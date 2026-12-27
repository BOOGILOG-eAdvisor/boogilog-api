package com.boogilog.api.roadmap.plan.dto;

import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker;
import com.boogilog.api.roadmap.school.DataStatus;
import java.util.List;

/**
 * GET /roadmaps/{id} : API 명세 v0.1 모양 (학기별로 블록을 묶음).
 * warnings   = 자동 배치 때 생긴 안내 (만들 때만)
 * shortfalls = 이 로드맵대로 다 들어도 모자란 졸업요건. 블록을 옮기거나 지울 때마다 다시 계산됨
 * tracks     = 이 로드맵의 1·2트랙. dataStatus 는 하나라도 자료가 없으면 UNSUPPORTED (전공 과목을 다 못 채움 → "준비 중" 안내)
 * Block.unitId = 학점을 센 트랙 (교양·빈칸·비교과는 null), Block.trackLabel = 과목 이름 위에 작게 띄울 말 ("웹공학 전선", "교양")
 */
public record RoadmapResponse(Long id, Long userId, String title, boolean isPrimary, String postgradPlan,
                              List<Semester> semesters, List<String> warnings,
                              List<GraduationGapChecker.Shortfall> shortfalls, DataStatus dataStatus,
                              List<Track> tracks) {

    public record Track(String unitId, String name, DataStatus dataStatus) {
    }

    public record Semester(int year, int semester, double credits, List<Block> blocks) {
    }

    public record Block(Long id, BlockType blockType, String courseCode, String programId, String title,
                        String category, Double credits, Double points, BlockStatus status, String reason,
                        String note, int sortOrder, String unitId, String trackLabel) {

        public Block(Long id, BlockType blockType, String courseCode, String programId, String title,
                     String category, Double credits, Double points, BlockStatus status, String reason,
                     String note, int sortOrder) {
            this(id, blockType, courseCode, programId, title, category, credits, points, status, reason, note,
                    sortOrder, null, null);
        }
    }
}
