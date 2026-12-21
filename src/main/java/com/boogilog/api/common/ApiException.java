package com.boogilog.api.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 서비스에서 던지는 공통 예외.
 * 상태 코드와 사용자에게 보여 줄 메시지를 같이 담는다.
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }
}
