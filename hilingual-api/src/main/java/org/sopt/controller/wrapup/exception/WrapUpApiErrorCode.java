package org.sopt.controller.wrapup.exception;

import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
public enum WrapUpApiErrorCode implements ErrorCode {
    // 400
    INVALID_TIME_CAPSULE_CONTENT(HttpStatus.BAD_REQUEST, 40053, "타임캡슐 내용은 공백을 제외하고 1자 이상, 300자 이하여야 합니다."),

    // 403
    WRAP_UP_NOT_OPEN(HttpStatus.FORBIDDEN, 40307, "연말결산 노출 기간이 아닙니다."),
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
