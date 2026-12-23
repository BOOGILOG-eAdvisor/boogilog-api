package com.boogilog.api.hompy.roomobject.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 방 안 위치. 좌표 범위(방 크기)는 기환이 화면이 정해지면 @Max로 막는다.
 */
public record PositionRequest(
        @NotNull @Min(0) Integer x,
        @NotNull @Min(0) Integer y
) {
}
