package org.sopt.timecapsule.exception;

import org.sopt.exception.base.HilingualBaseException;
import org.sopt.exception.code.ErrorCode;

public abstract class TimeCapsuleCoreException extends HilingualBaseException {
    protected TimeCapsuleCoreException(ErrorCode errorCode) {
        super(errorCode);
    }
}
