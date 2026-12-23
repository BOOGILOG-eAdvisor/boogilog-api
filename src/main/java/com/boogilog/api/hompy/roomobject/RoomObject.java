package com.boogilog.api.hompy.roomobject;

import com.boogilog.api.hompy.post.Post;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 사용자가 받은 미니룸 오브젝트 하나.
 * x, y는 방 안 위치. 사용자가 옮기기 전에는 null (프론트가 기본 자리에 둔다).
 */
@Entity
@Table(name = "room_objects")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoomObject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ObjectType type;

    /** 연결된 게시글. 연결을 바꿀 수 있어서 null도 허용한다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    private Post post;

    private Integer x;
    private Integer y;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime acquiredAt;

    public RoomObject(Long userId, ObjectType type, Post post) {
        this.userId = userId;
        this.type = type;
        this.post = post;
    }

    public boolean isOwnedBy(Long userId) {
        return this.userId.equals(userId);
    }

    public void linkTo(Post post) {
        this.post = post;
    }

    public void moveTo(int x, int y) {
        this.x = x;
        this.y = y;
    }
}
