package org.sopt.feedalarm.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.feedalarm.repository.FeedAlarmRepository;
import org.sopt.feedalarm.type.FeedAlarmType;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FeedAlarmRemover {
    
    private final FeedAlarmRepository feedAlarmRepository;

    public void deleteLikeDiaryAlarms(final Long userId, final Long diaryId) {
        feedAlarmRepository.deleteAllByUserIdAndTypeAndTargetId(userId, FeedAlarmType.LIKE_DIARY, diaryId);
    }

    public void deleteAllByUserId(final long userId) {
        feedAlarmRepository.deleteAllByUserId(userId);
    }
}
