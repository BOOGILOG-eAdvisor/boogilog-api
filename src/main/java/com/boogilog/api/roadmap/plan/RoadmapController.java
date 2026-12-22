package com.boogilog.api.roadmap.plan;

import com.boogilog.api.roadmap.plan.dto.BlockCreateRequest;
import com.boogilog.api.roadmap.plan.dto.BlockUpdateRequest;
import com.boogilog.api.roadmap.plan.dto.RoadmapCreateRequest;
import com.boogilog.api.roadmap.plan.dto.RoadmapResponse;
import com.boogilog.api.roadmap.plan.dto.RoadmapSummaryResponse;
import com.boogilog.api.roadmap.plan.dto.RoadmapUpdateRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로드맵 API (명세 v0.1 의 "로드맵" 7개) */
@RestController
@RequiredArgsConstructor
public class RoadmapController {

    private final RoadmapService service;

    @GetMapping("/me/roadmaps")
    public List<RoadmapSummaryResponse> list(@RequestHeader("X-User-Id") Long userId) {
        return service.list(userId);
    }

    @PostMapping("/me/roadmaps")
    @ResponseStatus(HttpStatus.CREATED)
    public RoadmapResponse create(@RequestHeader("X-User-Id") Long userId,
                                  @Valid @RequestBody RoadmapCreateRequest request) {
        return service.create(userId, request);
    }

    @GetMapping("/roadmaps/{roadmapId}")
    public RoadmapResponse detail(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId) {
        return service.detail(userId, roadmapId);
    }

    @PatchMapping("/roadmaps/{roadmapId}")
    public RoadmapResponse update(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId,
                                  @Valid @RequestBody RoadmapUpdateRequest request) {
        return service.update(userId, roadmapId, request);
    }

    @DeleteMapping("/roadmaps/{roadmapId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId) {
        service.delete(userId, roadmapId);
    }

    @PostMapping("/roadmaps/{roadmapId}/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public RoadmapResponse addBlock(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId,
                                    @Valid @RequestBody BlockCreateRequest request) {
        return service.addBlock(userId, roadmapId, request);
    }

    @PatchMapping("/roadmap-blocks/{blockId}")
    public RoadmapResponse updateBlock(@RequestHeader("X-User-Id") Long userId, @PathVariable Long blockId,
                                       @Valid @RequestBody BlockUpdateRequest request) {
        return service.updateBlock(userId, blockId, request);
    }

    @DeleteMapping("/roadmap-blocks/{blockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBlock(@RequestHeader("X-User-Id") Long userId, @PathVariable Long blockId) {
        service.deleteBlock(userId, blockId);
    }
}
