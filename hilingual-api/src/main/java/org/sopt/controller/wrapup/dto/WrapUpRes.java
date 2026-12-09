package org.sopt.controller.wrapup.dto;

import org.sopt.controller.wrapup.type.DiaryType;
import org.sopt.controller.wrapup.type.TimeType;

public record WrapUpRes(
        String nickname,
        DiaryType diaryType,
        Numbers numbers,
        WritingTime writingTime,   // 일기 0편이면 null
        DiaryCard firstDiary,      // 일기 0편이면 null
        DiaryCard longestDiary,    // 일기 0편이면 null
        TimeCapsule timeCapsule
) {
    public record Numbers(
            long entries,
            long letters,
            int longestStreak,
            long vocab
    ) {}

    public record WritingTime(
            TimeType timeType,
            String averageTime,    // HH:mm
            LatestDiaryCard latestDiary
    ) {}

    public record DiaryCard(
            Long diaryId,
            String writtenDate,    // yyyy-MM-dd
            String originalText,
            String imageUrl
    ) {}

    public record LatestDiaryCard(
            Long diaryId,
            String writtenDate,    // yyyy-MM-dd
            String originalText,
            String imageUrl,
            String savedTime       // HH:mm (현지 시각)
    ) {}

    public record TimeCapsule(
            boolean isSealed,
            String sealedAt        // yyyy-MM-dd'T'HH:mm:ss (현지 시각), 작성 전이면 null
    ) {}
}
