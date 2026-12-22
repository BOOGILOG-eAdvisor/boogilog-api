package com.boogilog.api.roadmap.plan.dto;

import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker;
import java.util.List;

/**
 * GET /roadmaps/{id} : API 명세 v0.1 모양 (학기별로 블록을 묶음).
 * warnings   = 자동 배치 때 생긴 안내 (만들 때만)
 * shortfalls = 이 로드맵대로 다 들어도 모자란 졸업요건. 블록을 옮기거나 지울 때마다 다시 계산됨
 */
public record RoadmapResponse(Long id, Long userId, String title, boolean isPrimary, String postgradPlan,
                              List<Semester> semesters, List<String> warnings,
                              List<GraduationGapChecker.Shortfall> shortfalls) {

    public record Semester(int year, int semester, double credits, List<Block> blocks) {
    }

    public record Block(Long id, BlockType blockType, String courseCode, String programId, String title,
                        String category, Double credits, Double points, BlockStatus status, String reason,
                        String note, int sortOrder) {
    }
}
