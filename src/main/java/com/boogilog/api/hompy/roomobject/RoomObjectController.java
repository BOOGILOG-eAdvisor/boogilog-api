package com.boogilog.api.hompy.roomobject;

import com.boogilog.api.hompy.roomobject.dto.LinkPostRequest;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "미니룸 오브젝트", description = "게시글을 쓰면 받는 방 오브젝트")
@RestController
@RequiredArgsConstructor
public class RoomObjectController {

    private final RoomObjectService roomObjectService;

    @Operation(summary = "받은 오브젝트 목록", description = "연결된 글 제목도 같이 내려줘요")
    @GetMapping("/users/{userId}/objects")
    public List<RoomObjectResponse> list(@PathVariable Long userId) {
        return roomObjectService.list(userId);
    }

    @Operation(summary = "오브젝트에 연결된 글 바꾸기", description = "내 오브젝트에 내 글만 연결할 수 있어요")
    @PatchMapping("/objects/{objectId}/post")
    public RoomObjectResponse linkPost(@RequestHeader("X-User-Id") Long userId,
                                       @PathVariable Long objectId,
                                       @Valid @RequestBody LinkPostRequest request) {
        return roomObjectService.linkPost(userId, objectId, request.postId());
    }
}
