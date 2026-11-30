package org.sopt.controller.diary.exception;

import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
public enum DiaryApiErrorCode implements ErrorCode {
    IMAGE_PURPOSE_INVALID(HttpStatus.BAD_REQUEST, 40012, "image.purpose 값이 잘못되었습니다."),
    RECOVERY_REQUIRED(HttpStatus.CONFLICT, 40907, "삭제한 날짜의 일기는 기록 살리기로만 작성할 수 있습니다."),
    ;

    public final HttpStatus httpStatus;
    private final int code;
    private final String message;

    @Override
    public HttpStatus getHttpStatus(){
        return httpStatus;
    }

    @Override
    public int getCode(){
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}