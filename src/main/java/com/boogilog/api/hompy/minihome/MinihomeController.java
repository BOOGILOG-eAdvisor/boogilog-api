package com.boogilog.api.hompy.minihome;

import com.boogilog.api.hompy.minihome.dto.MinihomeCard;
import com.boogilog.api.hompy.minihome.dto.MinihomeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import com.boogilog.api.hompy.minihome.dto.LikeResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "미니홈피", description = "미니홈피 한 화면, 좋아요, 미니홈피 탐색")
@RestController
@RequiredArgsConstructor
public class MinihomeController {

    private final MinihomeService minihomeService;

    @Operation(summary = "미니홈피 한 화면",
            description = "프로필, 방문자 수, 좋아요, 고정 글, 최신 글 5개, 오브젝트, 대표 배지. "
                    + "X-User-Id는 보는 사람(없어도 됨). 주인이 아니면 공개 설정이 PRIVATE일 때 403, 방문 기록은 하루 1번")
    @GetMapping("/users/{userId}/minihome")
    public MinihomeResponse get(@PathVariable Long userId,
                                @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return minihomeService.get(userId, viewerId);
    }

    @Operation(summary = "미니홈피 좋아요", description = "한 번만 눌린다(다시 눌러도 그대로). 내 미니홈피는 400, 비공개는 403")
    @PostMapping("/users/{userId}/like")
    public LikeResponse like(@PathVariable Long userId, @RequestHeader("X-User-Id") Long likerId) {
        return minihomeService.like(userId, likerId);
    }

    @Operation(summary = "미니홈피 좋아요 취소")
    @DeleteMapping("/users/{userId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlike(@PathVariable Long userId, @RequestHeader("X-User-Id") Long likerId) {
        minihomeService.unlike(userId, likerId);
    }

    @Operation(summary = "미니홈피 탐색", description = "볼 수 있는 미니홈피만 (같은 트랙만 공개한 곳은 같은 트랙 학생에게만). 이름은 공개 설정대로. unitId(트랙)로 거르기, sort=likes(인기순 = 좋아요 순, 기본) 또는 recent(최근 글 쓴 순)")
    @GetMapping("/minihomes")
    public List<MinihomeCard> explore(@RequestParam(required = false) String unitId,
                                      @RequestParam(defaultValue = "likes") String sort,
                                      @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return minihomeService.explore(unitId, sort, viewerId);
    }
}
