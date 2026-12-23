package com.boogilog.api.hompy.post;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.post.dto.PostCreateRequest;
import com.boogilog.api.hompy.post.dto.PostCreateResponse;
import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.post.dto.PostUpdateRequest;
import com.boogilog.api.hompy.roomobject.ObjectPicker;
import com.boogilog.api.hompy.roomobject.RoomObject;
import com.boogilog.api.hompy.roomobject.RoomObjectRepository;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private static final int MAX_PINNED = 3;

    private final PostRepository postRepository;
    private final PinnedPostRepository pinnedPostRepository;
    private final RoomObjectRepository roomObjectRepository;
    private final ObjectPicker objectPicker;

    /**
     * 글을 저장하고, 규칙(ObjectPicker)에 맞는 오브젝트 하나를 지급해서 글과 연결한다.
     * 한 트랜잭션이라 둘 중 하나라도 실패하면 둘 다 저장되지 않는다.
     */
    @Transactional
    public PostCreateResponse create(Long userId, PostCreateRequest request) {
        if (request.kind() != null && request.kind().getCategory() != request.category()) {
            throw ApiException.invalid("세부 구분(kind)이 카테고리와 맞지 않아요");
        }
        boolean achieved = Boolean.TRUE.equals(request.achieved());
        Post post = postRepository.save(new Post(
                userId, request.category(), request.title(), request.content(), achieved,
                request.visibility(), request.myRole(), request.resultUrl(), request.learned()));

        RoomObject object = roomObjectRepository.save(new RoomObject(
                userId, objectPicker.pick(request.category(), achieved, request.kind()), post));

        return new PostCreateResponse(PostResponse.from(post), RoomObjectResponse.from(object));
    }

    /** 비공개 글은 글쓴이만. 다른 사람에게는 없는 글처럼 404 */
    public PostResponse get(Long postId, Long viewerId) {
        Post post = findPost(postId);
        if (!post.isVisibleTo(viewerId)) {
            throw postNotFound();
        }
        return PostResponse.from(post);
    }

    /** category가 null이면 전체. 최신 글이 먼저. 다른 사람이 보면 공개 글만 */
    public List<PostResponse> list(Long userId, Category category, Long viewerId) {
        List<Post> posts = (category == null)
                ? postRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : postRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(userId, category);
        return posts.stream()
                .filter(post -> post.isVisibleTo(viewerId))
                .map(PostResponse::from)
                .toList();
    }

    /** 내 글만 고칠 수 있다. */
    @Transactional
    public PostResponse update(Long userId, Long postId, PostUpdateRequest request) {
        Post post = findMyPost(userId, postId);
        post.update(request.title(), request.content(), request.visibility(),
                request.myRole(), request.resultUrl(), request.learned());
        return PostResponse.from(post);
    }

    /**
     * 내 글만 지울 수 있다. 그 글로 받은 오브젝트도 같이 지운다 (12/22 회의).
     * 고정 글이었으면 고정에서도 뺀다.
     */
    @Transactional
    public void delete(Long userId, Long postId) {
        Post post = findMyPost(userId, postId);
        roomObjectRepository.deleteAllInBatch(roomObjectRepository.findByPost_Id(postId));
        pinnedPostRepository.deleteAllInBatch(pinnedPostRepository.findByPostId(postId));
        postRepository.delete(post);
    }

    /**
     * 고정 글을 통째로 다시 정한다. 보낸 순서가 곧 고정 순서(1~3).
     * 빈 배열을 보내면 고정이 모두 풀린다.
     */
    @Transactional
    public List<PostResponse> setPinned(Long userId, List<Long> postIds) {
        if (postIds.size() > MAX_PINNED) {
            throw ApiException.invalid("고정 글은 " + MAX_PINNED + "개까지 정할 수 있어요");
        }
        if (new HashSet<>(postIds).size() != postIds.size()) {
            throw ApiException.invalid("같은 글을 두 번 고정할 수 없어요");
        }
        List<Post> newPins = postIds.stream().map(id -> findMyPost(userId, id)).toList();

        // 기존 고정을 지우고(flush로 DB에 바로 반영) 새로 넣는다. 같은 키를 지웠다 넣어도 에러가 안 나게.
        pinnedPostRepository.deleteAllInBatch(pinnedPostRepository.findByUserIdOrderBySlotAsc(userId));
        pinnedPostRepository.flush();
        for (int i = 0; i < newPins.size(); i++) {
            pinnedPostRepository.save(new PinnedPost(userId, i + 1, newPins.get(i).getId()));
        }
        return newPins.stream().map(PostResponse::from).toList();
    }

    /** 고정 글을 slot 순서대로 (미니홈피 화면에서 씀). 보는 사람이 볼 수 없는 글은 뺀다 */
    public List<PostResponse> pinned(Long userId, Long viewerId) {
        return pinnedPostRepository.findByUserIdOrderBySlotAsc(userId).stream()
                .map(pin -> postRepository.findById(pin.getPostId()).orElse(null))
                .filter(Objects::nonNull)
                .filter(post -> post.isVisibleTo(viewerId))
                .map(PostResponse::from)
                .toList();
    }

    public Post findPost(Long postId) {
        return postRepository.findById(postId).orElseThrow(this::postNotFound);
    }

    private Post findMyPost(Long userId, Long postId) {
        Post post = findPost(postId);
        if (!post.isWrittenBy(userId)) {
            // 남의 비공개 글이면 있다는 것도 알려 주지 않는다
            if (!post.isVisibleTo(userId)) {
                throw postNotFound();
            }
            throw ApiException.forbidden("내가 쓴 글만 바꿀 수 있어요");
        }
        return post;
    }

    private ApiException postNotFound() {
        return ApiException.notFound("POST_NOT_FOUND", "게시글을 찾을 수 없어요");
    }
}
