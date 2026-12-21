package com.boogilog.api.roadmap.plan.dto;

import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import java.util.List;

/** GET /roadmaps/{id} : API 명세 v0.1 모양 (학기별로 블록을 묶음). warnings 는 자동 배치 때 생긴 안내 */
public record RoadmapResponse(Long id, Long userId, String title, boolean isPrimary, String postgradPlan,
                              List<Semester> semesters, List<String> warnings) {

    public record Semester(int year, int semester, double credits, List<Block> blocks) {
    }

    public record Block(Long id, BlockType blockType, String courseCode, String programId, String title,
                        String category, Double credits, Double points, BlockStatus status, String reason,
                        String note, int sortOrder) {
    }
}
