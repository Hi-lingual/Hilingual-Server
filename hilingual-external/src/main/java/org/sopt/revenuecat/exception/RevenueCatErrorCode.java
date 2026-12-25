package org.sopt.revenuecat.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum RevenueCatErrorCode implements ErrorCode {

    // 503
    REVENUECAT_API_ERROR(HttpStatus.SERVICE_UNAVAILABLE, 50309, "RevenueCat 서버 호출에 실패했습니다."),
    REVENUECAT_INVALID_RESPONSE(HttpStatus.SERVICE_UNAVAILABLE, 50310, "RevenueCat 응답이 비어있거나 잘못되었습니다."),
    ;

    private final HttpStatus httpStatus;
    private final int code;
    private final String message;
}
