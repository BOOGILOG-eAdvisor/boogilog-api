package com.boogilog.api.hompy.post;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.post.dto.PostCreateRequest;
import com.boogilog.api.hompy.post.dto.PostCreateResponse;
import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.roomobject.ObjectPicker;
import com.boogilog.api.hompy.roomobject.RoomObject;
import com.boogilog.api.hompy.roomobject.RoomObjectRepository;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final RoomObjectRepository roomObjectRepository;
    private final ObjectPicker objectPicker;

    /**
     * 글을 저장하고, 카테고리에 맞는 오브젝트 하나를 지급해서 글과 연결한다.
     * 한 트랜잭션이라 둘 중 하나라도 실패하면 둘 다 저장되지 않는다.
     */
    @Transactional
    public PostCreateResponse create(Long userId, PostCreateRequest request) {
        Post post = postRepository.save(
                new Post(userId, request.category(), request.title(), request.content()));

        RoomObjectResponse granted = objectPicker.pick(post)
                .map(type -> roomObjectRepository.save(new RoomObject(userId, type, post)))
                .map(RoomObjectResponse::from)
                .orElse(null);

        return new PostCreateResponse(PostResponse.from(post), granted);
    }

    public PostResponse get(Long postId) {
        return PostResponse.from(findPost(postId));
    }

    /** category가 null이면 전체, 있으면 그 카테고리만. 최신 글이 먼저. */
    public List<PostResponse> list(Long userId, Category category) {
        List<Post> posts = (category == null)
                ? postRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : postRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(userId, category);
        return posts.stream().map(PostResponse::from).toList();
    }

    public Post findPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> ApiException.notFound("POST_NOT_FOUND", "게시글을 찾을 수 없어요"));    }
}
