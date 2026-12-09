package org.sopt.controller.wrapup.service;

import org.junit.jupiter.api.Test;
import org.sopt.controller.wrapup.exception.WrapUpNotOpenException;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WrapUpPeriodValidatorTest {

    private final WrapUpPeriodValidator validator =
            new WrapUpPeriodValidator("2026-12-15T00:00:00+09:00", "2027-01-16T00:00:00+09:00");

    @Test
    void 오픈_시각부터_열린다() {
        assertThatCode(() -> validator.validateOpen(OffsetDateTime.parse("2026-12-15T00:00:00+09:00").toInstant()))
                .doesNotThrowAnyException();
    }

    @Test
    void 종료일_23시_59분까지_열려_있다() {
        assertThatCode(() -> validator.validateOpen(OffsetDateTime.parse("2027-01-15T23:59:59+09:00").toInstant()))
                .doesNotThrowAnyException();
    }

    @Test
    void 오픈_전에는_막힌다() {
        assertThatThrownBy(() -> validator.validateOpen(OffsetDateTime.parse("2026-12-14T23:59:59+09:00").toInstant()))
                .isInstanceOf(WrapUpNotOpenException.class);
    }

    @Test
    void 종료_후에는_막힌다() {
        assertThatThrownBy(() -> validator.validateOpen(OffsetDateTime.parse("2027-01-16T00:00:00+09:00").toInstant()))
                .isInstanceOf(WrapUpNotOpenException.class);
    }
}
