package com.boogilog.api.hompy.post;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.home.HomeAccess;
import com.boogilog.api.hompy.post.dto.LikeCountResponse;
import com.boogilog.api.hompy.post.dto.PostCreateRequest;
import com.boogilog.api.hompy.post.dto.PostCreateResponse;
import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.post.dto.PostUpdateRequest;
import com.boogilog.api.hompy.roomobject.ObjectPicker;
import com.boogilog.api.hompy.roomobject.RoomObject;
import com.boogilog.api.hompy.roomobject.RoomObjectRepository;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import com.boogilog.api.member.notification.NotificationKind;
import com.boogilog.api.member.notification.NotificationService;
import com.boogilog.api.member.privacy.PrivacyFields;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final com.boogilog.api.ai.PostSummarizer summarizer;

    private static final int MAX_PINNED = 3;

    private final PostRepository postRepository;
    private final PinnedPostRepository pinnedPostRepository;
    private final PostLikeRepository likeRepository;
    private final RoomObjectRepository roomObjectRepository;
    private final ObjectPicker objectPicker;
    private final HomeAccess homeAccess;
    private final NotificationService notificationService;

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

        summarizer.afterCommit(post.getId(), post.getTitle(), post.getContent());
        return new PostCreateResponse(PostResponse.from(post), RoomObjectResponse.from(object));
    }

    /** 볼 수 없는 글(비공개 글, 비공개 부기홈, 게시글 항목 비공개)은 없는 글처럼 404 */
    public PostResponse get(Long postId, Long viewerId) {
        Post post = findPost(postId);
        if (!canRead(post, viewerId)) {
            throw postNotFound();
        }
        return responses(List.of(post), viewerId).get(0);
    }

    /**
     * category가 null이면 전체. 다른 사람이 보면 볼 수 있는 글만.
     * sort: new(최신순, 기본) / like(좋아요순) / manual(직접 정렬, 순서 안 정한 글은 뒤에 최신순)
     */
    public List<PostResponse> list(Long userId, Category category, Long viewerId, String sort) {
        boolean isOwner = Objects.equals(userId, viewerId);
        if (!isOwner && (!homeAccess.canViewHome(userId, viewerId)
                || !homeAccess.canSee(userId, viewerId, PrivacyFields.POST))) {
            return List.of();
        }
        List<Post> posts = (category == null)
                ? postRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : postRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(userId, category);
        List<PostResponse> result = responses(
                posts.stream().filter(post -> post.isVisibleTo(viewerId)).toList(), viewerId);
        if ("like".equalsIgnoreCase(sort)) {
            return result.stream()
                    .sorted(Comparator.comparingLong(PostResponse::likeCount).reversed()
                            .thenComparing(PostResponse::createdAt, Comparator.reverseOrder()))
                    .toList();
        }
        if ("manual".equalsIgnoreCase(sort)) {
            return result.stream()
                    .sorted(Comparator.comparing(PostResponse::displayOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(PostResponse::createdAt, Comparator.reverseOrder()))
                    .toList();
        }
        return result;
    }

    /** 내 글만 고칠 수 있다. */
    @Transactional
    public PostResponse update(Long userId, Long postId, PostUpdateRequest request) {
        Post post = findMyPost(userId, postId);
        post.update(request.title(), request.content(), request.visibility(),
                request.myRole(), request.resultUrl(), request.learned());
        return responses(List.of(post), userId).get(0);
    }

    /**
     * 내 글만 지울 수 있다. 그 글로 받은 오브젝트·좋아요도 같이 지운다 (12/22 회의).
     * 고정 글이었으면 고정에서도 뺀다.
     */
    @Transactional
    public void delete(Long userId, Long postId) {
        Post post = findMyPost(userId, postId);
        roomObjectRepository.deleteAllInBatch(roomObjectRepository.findByPost_Id(postId));
        pinnedPostRepository.deleteAllInBatch(pinnedPostRepository.findByPostId(postId));
        likeRepository.deleteAllInBatch(likeRepository.findByPostId(postId));
        postRepository.delete(post);
    }

    /** 좋아요. 이미 눌렀으면 그대로. 내 글에는 못 누른다. 글쓴이에게 알림 */
    @Transactional
    public LikeCountResponse like(Long userId, Long postId) {
        Post post = findPost(postId);
        if (!canRead(post, userId)) {
            throw postNotFound();
        }
        if (post.isWrittenBy(userId)) {
            throw ApiException.invalid("내 글에는 좋아요를 누를 수 없어요");
        }
        PostLike.Key key = new PostLike.Key(userId, postId);
        if (!likeRepository.existsById(key)) {
            likeRepository.save(new PostLike(userId, postId));
            long count = likeRepository.countByPostId(postId);
            notificationService.notify(post.getUserId(), userId, NotificationKind.LIKE,
                    post.getTitle() + " ♥ " + count, "/v2/posts?postId=" + postId);
        }
        return new LikeCountResponse(likeRepository.countByPostId(postId), true);
    }

    /** 좋아요 취소. 안 눌렀으면 아무 일도 안 한다 */
    @Transactional
    public LikeCountResponse unlike(Long userId, Long postId) {
        likeRepository.deleteById(new PostLike.Key(userId, postId));
        return new LikeCountResponse(likeRepository.countByPostId(postId), false);
    }

    /**
     * 직접 정렬: 보낸 순서대로 1, 2, 3… 보내지 않은 내 글은 순서가 지워져 뒤로 간다 (최신순).
     */
    @Transactional
    public List<PostResponse> setOrder(Long userId, List<Long> postIds) {
        if (new HashSet<>(postIds).size() != postIds.size()) {
            throw ApiException.invalid("같은 글이 두 번 들어 있어요");
        }
        List<Post> ordered = postIds.stream().map(id -> findMyPost(userId, id)).toList();
        postRepository.findByUserIdOrderByCreatedAtDesc(userId).forEach(p -> p.changeDisplayOrder(null));
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).changeDisplayOrder(i + 1);
        }
        return list(userId, null, userId, "manual");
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
        return responses(newPins, userId);
    }

    /** 고정 글을 slot 순서대로 (미니홈피 화면에서 씀). 보는 사람이 볼 수 없는 글은 뺀다 */
    public List<PostResponse> pinned(Long userId, Long viewerId) {
        List<Post> posts = pinnedPostRepository.findByUserIdOrderBySlotAsc(userId).stream()
                .map(pin -> postRepository.findById(pin.getPostId()).orElse(null))
                .filter(Objects::nonNull)
                .filter(post -> canRead(post, viewerId))
                .toList();
        return responses(posts, viewerId);
    }

    /** 최신 글 n개 (미니홈피 화면에서 씀) */
    public List<PostResponse> recent(Long userId, Long viewerId, int limit) {
        return list(userId, null, viewerId, "new").stream().limit(limit).toList();
    }

    /** 좋아요 수·내가 눌렀는지를 붙여서 응답으로 바꾼다 (순서 유지) */
    public List<PostResponse> responses(List<Post> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> ids = posts.stream().map(Post::getId).toList();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : likeRepository.countGroupByPostId(ids)) {
            counts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        Set<Long> liked = viewerId == null ? Set.of()
                : likeRepository.findByUserIdAndPostIdIn(viewerId, ids).stream()
                        .map(PostLike::getPostId).collect(Collectors.toSet());
        return posts.stream()
                .map(p -> PostResponse.of(p, counts.getOrDefault(p.getId(), 0L), liked.contains(p.getId())))
                .toList();
    }

    public Post findPost(Long postId) {
        return postRepository.findById(postId).orElseThrow(this::postNotFound);
    }

    /** 글쓴이이거나, 공개 글 + 부기홈을 볼 수 있음 + 공개 설정 '게시글' 항목이 허락 */
    private boolean canRead(Post post, Long viewerId) {
        if (post.isWrittenBy(viewerId)) {
            return true;
        }
        return post.isVisibleTo(viewerId)
                && homeAccess.canViewHome(post.getUserId(), viewerId)
                && homeAccess.canSee(post.getUserId(), viewerId, PrivacyFields.POST);
    }

    private Post findMyPost(Long userId, Long postId) {
        Post post = findPost(postId);
        if (!post.isWrittenBy(userId)) {
            // 남의 볼 수 없는 글이면 있다는 것도 알려 주지 않는다
            if (!canRead(post, userId)) {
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
