package org.sopt.controller.wrapup.type;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class WrapUpTypeTest {

    @ParameterizedTest
    @CsvSource({
            "0, FRESH_START", "3, FRESH_START",
            "4, JUST_VIBING", "10, JUST_VIBING",
            "11, ON_A_ROLL", "50, ON_A_ROLL",
            "51, LOCKED_IN", "99, LOCKED_IN",
            "100, BUILT_DIFFERENT", "366, BUILT_DIFFERENT"
    })
    void 일기_수_경계값으로_유형을_정한다(long entries, DiaryType expected) {
        assertThat(DiaryType.from(entries)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "05:00, EARLY_BIRD", "10:59, EARLY_BIRD",
            "11:00, DAYDREAMER", "17:59, DAYDREAMER",
            "18:00, GOLDEN_HOUR", "21:59, GOLDEN_HOUR",
            "22:00, NIGHT_OWL", "00:00, NIGHT_OWL", "04:59, NIGHT_OWL"
    })
    void 평균_시각_경계값으로_시간_유형을_정한다(String time, TimeType expected) {
        assertThat(TimeType.from(LocalTime.parse(time))).isEqualTo(expected);
    }
}
