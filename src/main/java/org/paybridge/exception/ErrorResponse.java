package org.paybridge.exception;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class ErrorResponse {

    private final boolean success = false;
    private final ErrorDetail error;
    private final LocalDateTime timestamp;

    public static ErrorResponse of(ErrorCode errorCode) {
        return ErrorResponse.builder()
                .error(ErrorDetail.of(errorCode))
                .timestamp(LocalDateTime.now())
                .build();
    }
}
