package org.sopt.controller.wrapup.dto;

// 글자 수를 코드 포인트 기준으로 세야 해서 @Size 대신 서비스에서 직접 검증함
public record TimeCapsuleReq(
        String content
) {
}
