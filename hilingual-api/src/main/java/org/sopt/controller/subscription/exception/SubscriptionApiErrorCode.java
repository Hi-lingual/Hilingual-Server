package org.sopt.controller.subscription.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SubscriptionApiErrorCode implements ErrorCode {

    // 400
    INVALID_WEBHOOK_PAYLOAD(HttpStatus.BAD_REQUEST, 40054, "웹훅 요청 본문이 올바르지 않습니다."),

    // 401
    INVALID_WEBHOOK_AUTHORIZATION(HttpStatus.UNAUTHORIZED, 40105, "웹훅 인증에 실패했습니다."),
    ;

    private final HttpStatus httpStatus;
    private final int code;
    private final String message;
}
