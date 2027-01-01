package com.boogilog.api.hompy.post;

import com.boogilog.api.hompy.post.dto.LikeCountResponse;
import com.boogilog.api.hompy.post.dto.PostCreateRequest;
import com.boogilog.api.hompy.post.dto.PostCreateResponse;
import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.post.dto.PostUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "게시글", description = "미니홈피 블로그 글")
@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @Operation(summary = "게시글 등록",
            description = "글을 저장하고 오브젝트 하나를 지급해요. 공모전·자격증은 achieved=true면 트로피·자격증 액자. "
                    + "kind(세부 구분)를 고르면 그 오브젝트, 안 고르면 공모전 참가 명찰·자격증 문제집·나머지는 랜덤")
    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostCreateResponse create(@RequestHeader("X-User-Id") Long userId,
                                     @Valid @RequestBody PostCreateRequest request) {
        return postService.create(userId, request);
    }

    @Operation(summary = "게시글 상세", description = "비공개 글은 글쓴이만 볼 수 있어요 (다른 사람은 404)")
    @GetMapping("/posts/{postId}")
    public PostResponse get(@PathVariable Long postId,
                            @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return postService.get(postId, viewerId);
    }

    @Operation(summary = "사용자 게시글 목록",
            description = "category로 거르기. sort=new(최신순, 기본) / like(좋아요순) / manual(직접 정렬). "
                    + "다른 사람이 보면 볼 수 있는 글만 (공개 설정 '게시글' 항목이 막혀 있으면 빈 배열)")
    @GetMapping("/users/{userId}/posts")
    public List<PostResponse> list(@PathVariable Long userId,
                                   @RequestParam(required = false) Category category,
                                   @RequestParam(defaultValue = "new") String sort,
                                   @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return postService.list(userId, category, viewerId, sort);
    }

    @Operation(summary = "게시글 좋아요", description = "다시 눌러도 그대로. 내 글은 400. 글쓴이에게 알림이 가요")
    @PostMapping("/posts/{postId}/like")
    public LikeCountResponse like(@RequestHeader("X-User-Id") Long userId, @PathVariable Long postId) {
        return postService.like(userId, postId);
    }

    @Operation(summary = "게시글 좋아요 취소")
    @DeleteMapping("/posts/{postId}/like")
    public LikeCountResponse unlike(@RequestHeader("X-User-Id") Long userId, @PathVariable Long postId) {
        return postService.unlike(userId, postId);
    }

    @Operation(summary = "게시글 직접 정렬", description = "[postId, postId, …] 순서대로 1, 2, 3… 빠진 글은 뒤에 최신순")
    @PutMapping("/me/post-order")
    public List<PostResponse> setOrder(@RequestHeader("X-User-Id") Long userId, @RequestBody List<Long> postIds) {
        return postService.setOrder(userId, postIds);
    }

    @Operation(summary = "게시글 수정", description = "바꿀 값만 보내요. 내 글만 고칠 수 있어요")
    @PatchMapping("/posts/{postId}")
    public PostResponse update(@RequestHeader("X-User-Id") Long userId,
                               @PathVariable Long postId,
                               @Valid @RequestBody PostUpdateRequest request) {
        return postService.update(userId, postId, request);
    }

    @Operation(summary = "게시글 삭제", description = "이 글로 받은 오브젝트도 같이 지워져요")
    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long userId, @PathVariable Long postId) {
        postService.delete(userId, postId);
    }

    @Operation(summary = "고정 글 3개 지정", description = "[postId, postId, postId] 순서대로 고정. 빈 배열이면 고정 해제")
    @PutMapping("/me/pinned-posts")
    public List<PostResponse> setPinned(@RequestHeader("X-User-Id") Long userId,
                                        @RequestBody List<Long> postIds) {
        return postService.setPinned(userId, postIds);
    }
}
