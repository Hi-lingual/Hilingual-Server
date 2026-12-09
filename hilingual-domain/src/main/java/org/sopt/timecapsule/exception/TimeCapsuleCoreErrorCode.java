package org.sopt.timecapsule.exception;

import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
public enum TimeCapsuleCoreErrorCode implements ErrorCode {

    // 409
    TIME_CAPSULE_ALREADY_SEALED(HttpStatus.CONFLICT, 40908, "이미 타임캡슐을 작성했습니다."),
    ;

    public final HttpStatus httpStatus;
    private final int code;
    private final String message;

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
