package org.sopt.controller.wrapup.api;

import lombok.RequiredArgsConstructor;
import org.sopt.controller.wrapup.dto.TimeCapsuleReq;
import org.sopt.controller.wrapup.dto.WrapUpRes;
import org.sopt.controller.wrapup.service.WrapUpService;
import org.sopt.jwt.annotation.UserId;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/wrap-up/2026")
public class WrapUpController {

    private final WrapUpService wrapUpService;

    // 2026 연말결산 조회 API (진입할 때마다 최신 값으로 계산)
    @GetMapping
    public ResponseEntity<WrapUpRes> getWrapUp(
            @UserId Long userId
    ) {
        return ResponseEntity.ok(wrapUpService.getWrapUp(userId));
    }

    // 2026 타임캡슐 작성 API (회원당 1회, 수정·삭제 불가)
    @PostMapping("/time-capsule")
    public ResponseEntity<Void> sealTimeCapsule(
            @UserId Long userId,
            @RequestBody TimeCapsuleReq req
    ) {
        wrapUpService.sealTimeCapsule(userId, req.content());
        return ResponseEntity.ok().build();
    }
}
