package org.sopt.subscription.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.sopt.common.config.BaseTimeEntity;
import org.sopt.subscription.type.SubscriptionEventStatus;

import java.time.LocalDateTime;

import static org.sopt.subscription.domain.SubscriptionEventTableConstants.*;

@Entity
@Table(
        name = TABLE_SUBSCRIPTION_EVENT,
        uniqueConstraints = {
                @UniqueConstraint(name = UK_SUBSCRIPTION_EVENT_EVENT_ID, columnNames = {COLUMN_EVENT_ID})
        }
)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class SubscriptionEvent extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID)
    private Long id;

    @Column(name = COLUMN_EVENT_ID, nullable = false, length = EVENT_ID_MAX_LENGTH)
    private String eventId;

    // 새 이벤트 타입이 추가돼도 저장이 실패하지 않도록 enum이 아닌 문자열로 저장함
    @Column(name = COLUMN_EVENT_TYPE, nullable = false, length = EVENT_TYPE_MAX_LENGTH)
    private String eventType;

    @Column(name = COLUMN_APP_USER_ID, length = APP_USER_ID_MAX_LENGTH)
    private String appUserId;

    @Column(name = COLUMN_ENVIRONMENT, length = ENVIRONMENT_MAX_LENGTH)
    private String environment;

    @Column(name = COLUMN_EVENT_AT)
    private LocalDateTime eventAt;

    @Column(name = COLUMN_PAYLOAD, nullable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_STATUS, nullable = false, length = STATUS_MAX_LENGTH)
    private SubscriptionEventStatus status;

    @Column(name = COLUMN_PROCESSED_AT)
    private LocalDateTime processedAt;

    public static SubscriptionEvent received(
            final String eventId,
            final String eventType,
            final String appUserId,
            final String environment,
            final LocalDateTime eventAt,
            final String payload
    ) {
        return new SubscriptionEvent(
                null, eventId, eventType, appUserId, environment, eventAt, payload,
                SubscriptionEventStatus.RECEIVED, null
        );
    }

    public void markProcessed(final LocalDateTime now) {
        this.status = SubscriptionEventStatus.PROCESSED;
        this.processedAt = now;
    }

    public void markFailed(final LocalDateTime now) {
        this.status = SubscriptionEventStatus.FAILED;
        this.processedAt = now;
    }

    public boolean isProcessed() {
        return status == SubscriptionEventStatus.PROCESSED;
    }
}
