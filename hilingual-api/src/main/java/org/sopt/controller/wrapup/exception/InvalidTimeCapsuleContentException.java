package org.sopt.controller.wrapup.exception;

import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

public class InvalidTimeCapsuleContentException extends WrapUpApiException {
    public InvalidTimeCapsuleContentException(ErrorCode errorCode) {
        super(errorCode);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.BAD_REQUEST;
    }
}
