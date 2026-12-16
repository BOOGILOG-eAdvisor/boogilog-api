package com.boogilog.api.hompy.post;

import com.boogilog.api.hompy.post.dto.PostCreateRequest;
import com.boogilog.api.hompy.post.dto.PostCreateResponse;
import com.boogilog.api.hompy.post.dto.PostResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    /** 로그인이 붙기 전까지는 X-User-Id 헤더로 글쓴이를 받는다. */
    @Operation(summary = "게시글 등록", description = "글을 저장하고 카테고리에 맞는 오브젝트 하나를 랜덤으로 지급해요")
    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostCreateResponse create(@RequestHeader("X-User-Id") Long userId,
                                     @Valid @RequestBody PostCreateRequest request) {
        return postService.create(userId, request);
    }

    @Operation(summary = "게시글 상세")
    @GetMapping("/posts/{postId}")
    public PostResponse get(@PathVariable Long postId) {
        return postService.get(postId);
    }

    @Operation(summary = "사용자 게시글 목록", description = "category를 넣으면 그 카테고리만 보여 줘요")
    @GetMapping("/users/{userId}/posts")
    public List<PostResponse> list(@PathVariable Long userId,
                                   @RequestParam(required = false) Category category) {
        return postService.list(userId, category);
    }
}
