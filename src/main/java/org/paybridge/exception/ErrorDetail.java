package org.paybridge.exception;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ErrorDetail {

    private final String code;
    private final String message;

    public static ErrorDetail of(ErrorCode errorCode) {
        return ErrorDetail.builder()
                .code(errorCode.name())
                .message(errorCode.getMessage())
                .build();
    }
}
