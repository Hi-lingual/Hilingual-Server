package org.sopt.controller.diary.exception;

import lombok.RequiredArgsConstructor;
import org.sopt.exception.code.ErrorCode;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
public enum DiaryApiErrorCode implements ErrorCode {
    IMAGE_PURPOSE_INVALID(HttpStatus.BAD_REQUEST, 40012, "image.purpose 값이 잘못되었습니다."),
    RECOVERY_REQUIRED(HttpStatus.CONFLICT, 40907, "삭제한 날짜의 일기는 기록 살리기로만 작성할 수 있습니다."),
    FEEDBACK_SENTENCE_TOO_LONG(HttpStatus.INTERNAL_SERVER_ERROR, 50012, "피드백 문장이 너무 길어 저장할 수 없습니다."),
    INVALID_CHARACTER(HttpStatus.INTERNAL_SERVER_ERROR, 50013, "특수문자로 인해 피드백을 생성할 수 없습니다."),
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