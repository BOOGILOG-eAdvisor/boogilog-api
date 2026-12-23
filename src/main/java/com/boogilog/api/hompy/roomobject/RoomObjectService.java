package com.boogilog.api.hompy.roomobject;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.hompy.post.Post;
import com.boogilog.api.hompy.post.PostService;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomObjectService {

    private final RoomObjectRepository roomObjectRepository;
    private final PostService postService;

    /** 받은 오브젝트 전부. 비공개 글과 연결된 건 다른 사람에게 글 정보를 숨긴다 */
    public List<RoomObjectResponse> list(Long userId, Long viewerId) {
        return roomObjectRepository.findByUserIdOrderByAcquiredAtAsc(userId).stream()
                .map(object -> RoomObjectResponse.from(object, viewerId))
                .toList();
    }

    /** 오브젝트에 연결된 글을 바꾼다. 내 오브젝트에 내 글만 연결할 수 있다. */
    @Transactional
    public RoomObjectResponse linkPost(Long userId, Long objectId, Long postId) {
        RoomObject object = findMyObject(userId, objectId);
        Post post = postService.findPost(postId);
        if (!post.isWrittenBy(userId)) {
            throw ApiException.forbidden("내가 쓴 글만 연결할 수 있어요");
        }
        object.linkTo(post);
        return RoomObjectResponse.from(object);
    }

    /** 방 안 위치를 저장한다. 내 오브젝트만 옮길 수 있다. */
    @Transactional
    public RoomObjectResponse move(Long userId, Long objectId, int x, int y) {
        RoomObject object = findMyObject(userId, objectId);
        object.moveTo(x, y);
        return RoomObjectResponse.from(object);
    }

    private RoomObject findMyObject(Long userId, Long objectId) {
        RoomObject object = roomObjectRepository.findById(objectId)
                .orElseThrow(() -> ApiException.notFound("OBJECT_NOT_FOUND", "오브젝트를 찾을 수 없어요"));
        if (!object.isOwnedBy(userId)) {
            throw ApiException.forbidden("내 오브젝트만 바꿀 수 있어요");
        }
        return object;
    }
}
