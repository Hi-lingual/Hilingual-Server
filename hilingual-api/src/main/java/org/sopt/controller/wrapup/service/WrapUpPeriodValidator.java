package org.sopt.controller.wrapup.service;

import org.sopt.controller.wrapup.exception.WrapUpApiErrorCode;
import org.sopt.controller.wrapup.exception.WrapUpNotOpenException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;

/**
 * 연말결산 노출 기간 검증. [openAt, closeAt)
 * 기본값은 운영 기간(2026-12-15 00:00 ~ 2027-01-15 23:59 KST)이고, QA 서버는 WRAP_UP_OPEN_AT / WRAP_UP_CLOSE_AT로 기간을 바꿈.
 */
@Component
public class WrapUpPeriodValidator {

    private final Instant openAt;
    private final Instant closeAt;

    public WrapUpPeriodValidator(
            @Value("${wrap-up.open-at}") final String openAt,
            @Value("${wrap-up.close-at}") final String closeAt
    ) {
        this.openAt = OffsetDateTime.parse(openAt).toInstant();
        this.closeAt = OffsetDateTime.parse(closeAt).toInstant();
    }

    public void validateOpen(final Instant now) {
        if (now.isBefore(openAt) || !now.isBefore(closeAt)) {
            throw new WrapUpNotOpenException(WrapUpApiErrorCode.WRAP_UP_NOT_OPEN);
        }
    }
}
