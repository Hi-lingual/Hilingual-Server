package org.sopt.controller.wrapup.exception;

import org.sopt.exception.base.HilingualBaseException;
import org.sopt.exception.code.ErrorCode;

public abstract class WrapUpApiException extends HilingualBaseException {
    protected WrapUpApiException(ErrorCode errorCode) {
        super(errorCode);
    }
}
