package org.sopt.controller.wrapup.service;

import org.sopt.diary.domain.Diary;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * 연말결산 계산에 필요한 일기 값만 모은 것.
 * savedAt은 createdAt(UTC)을 회원 현지 시각으로 바꾼 값.
 */
public record WrapUpDiary(
        Long diaryId,
        LocalDate writtenDate,
        String originalText,
        String imageKey,
        LocalDateTime savedAt
) {
    public static WrapUpDiary of(final Diary diary, final ZoneId userZone) {
        LocalDateTime savedAt = diary.getCreatedAt()
                .atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(userZone)
                .toLocalDateTime();
        return new WrapUpDiary(
                diary.getId(),
                diary.getWrittenDate(),
                diary.getOriginalText(),
                diary.getImageUrl(),
                savedAt
        );
    }

    // 코드 포인트 기준으로 글자 수를 셈
    public int letterCount() {
        return originalText == null ? 0 : originalText.codePointCount(0, originalText.length());
    }
}
