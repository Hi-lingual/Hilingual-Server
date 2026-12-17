package org.sopt.topic.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.topic.domian.Topic;
import org.sopt.usercalendar.domain.UserCalendar;
import org.sopt.usercalendar.domain.WriteStatus;
import org.sopt.usercalendar.dto.UserCalendarTopicRes;
import org.sopt.usercalendar.exception.UserCalendarCoreErrorCode;
import org.sopt.usercalendar.exception.UserCalendarTopicNotFoundException;
import org.sopt.usercalendar.facade.UserCalendarFacade;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TopicFacade {

    private final TopicRetriever topicRetriever;
    private final UserCalendarFacade userCalendarFacade;

    public UserCalendarTopicRes findTopicByDate(Long userId, LocalDate date, ZoneId userZone) {
        Optional<UserCalendar> userCalendar = userCalendarFacade.findByUserIdAndDate(userId, date);
        if (userCalendar.isPresent() && userCalendar.get().getStatus() == WriteStatus.DELETED) {
            // 삭제한 날짜는 기록 살리기로 다시 작성하므로 remainingTime은 -1, 주제는 그대로 반환
            return topicRetriever.findByDate(date)
                    .map(topic -> UserCalendarTopicRes.of(topic.getTopicKor(), topic.getTopicEn(), -1))
                    .orElseGet(() -> UserCalendarTopicRes.of(" ", " ", -1));
        }

        final Topic topic = topicRetriever.findByDate(date)
                .orElseThrow(() -> new UserCalendarTopicNotFoundException(UserCalendarCoreErrorCode.TOPIC_NOT_FOUND));

        int remainingTime = calculateRemainingMinutesUntilDeadline(date, userZone);
        return UserCalendarTopicRes.of(topic.getTopicKor(), topic.getTopicEn(), remainingTime);
    }

    public Optional<Topic> findByDate(final LocalDate date){
        return topicRetriever.findByDate(date);
    }

    private int calculateRemainingMinutesUntilDeadline(LocalDate topicDate, ZoneId userZone) {
        final ZonedDateTime now = ZonedDateTime.now(userZone);
        final ZonedDateTime deadline = topicDate.plusDays(2).atStartOfDay(userZone);
        long secondsRemaining = Duration.between(now, deadline).getSeconds();

        if (secondsRemaining <= 0) return 0;
        if (secondsRemaining <= 60) return 1;
        return (int) Math.ceil(secondsRemaining / 60.0);
    }

}
