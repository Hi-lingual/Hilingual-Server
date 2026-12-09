package org.sopt.timecapsule.exception;

import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

public class TimeCapsuleAlreadySealedException extends TimeCapsuleCoreException {
    public TimeCapsuleAlreadySealedException(ErrorCode errorCode) {
        super(errorCode);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.CONFLICT;
    }
}
