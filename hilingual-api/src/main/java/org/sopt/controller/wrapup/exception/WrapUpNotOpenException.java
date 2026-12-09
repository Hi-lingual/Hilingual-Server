package org.sopt.controller.wrapup.exception;

import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

public class WrapUpNotOpenException extends WrapUpApiException {
    public WrapUpNotOpenException(ErrorCode errorCode) {
        super(errorCode);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.FORBIDDEN;
    }
}
