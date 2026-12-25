package org.sopt.subscription.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.sopt.common.config.BaseTimeEntity;
import org.sopt.subscription.dto.SubscriptionSnapshot;
import org.sopt.user.domain.User;

import java.time.LocalDateTime;

import static org.sopt.subscription.domain.UserSubscriptionTableConstants.*;

@Entity
@Table(
        name = TABLE_USER_SUBSCRIPTION,
        uniqueConstraints = {
                @UniqueConstraint(name = UK_USER_SUBSCRIPTION_USER, columnNames = {COLUMN_USER_ID})
        }
)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class UserSubscription extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = COLUMN_USER_ID, nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = COLUMN_PRODUCT_ID, length = PRODUCT_ID_MAX_LENGTH)
    private String productId;

    @Column(name = COLUMN_STORE, length = STORE_MAX_LENGTH)
    private String store;

    @Column(name = COLUMN_EXPIRES_AT)
    private LocalDateTime expiresAt;

    @Column(name = COLUMN_GRACE_PERIOD_EXPIRES_AT)
    private LocalDateTime gracePeriodExpiresAt;

    @Column(name = COLUMN_UNSUBSCRIBE_DETECTED_AT)
    private LocalDateTime unsubscribeDetectedAt;

    @Column(name = COLUMN_BILLING_ISSUE_DETECTED_AT)
    private LocalDateTime billingIssueDetectedAt;

    @Column(name = COLUMN_REFUNDED_AT)
    private LocalDateTime refundedAt;

    @Column(name = COLUMN_IS_SANDBOX, nullable = false)
    private Boolean isSandbox;

    @Column(name = COLUMN_LAST_SYNCED_AT, nullable = false)
    private LocalDateTime lastSyncedAt;

    public static UserSubscription create(final User user, final SubscriptionSnapshot snapshot, final LocalDateTime syncedAt) {
        UserSubscription subscription = new UserSubscription();
        subscription.user = user;
        subscription.apply(snapshot, syncedAt);
        return subscription;
    }

    // RevenueCat 조회 결과로 전체 값을 덮어씀 (부분 갱신하지 않음)
    // syncedAt은 RevenueCat 응답의 request_date이며, 이미 저장된 결과보다 오래된 결과면 무시함
    public void apply(final SubscriptionSnapshot snapshot, final LocalDateTime syncedAt) {
        if (lastSyncedAt != null && syncedAt.isBefore(lastSyncedAt)) {
            return;
        }
        this.productId = snapshot.productId();
        this.store = snapshot.store();
        this.expiresAt = snapshot.expiresAt();
        this.gracePeriodExpiresAt = snapshot.gracePeriodExpiresAt();
        this.unsubscribeDetectedAt = snapshot.unsubscribeDetectedAt();
        this.billingIssueDetectedAt = snapshot.billingIssueDetectedAt();
        this.refundedAt = snapshot.refundedAt();
        this.isSandbox = snapshot.isSandbox();
        this.lastSyncedAt = syncedAt;
    }

    // 만료일 또는 결제 실패 유예 기간이 남아 있으면 구독 중으로 판정함
    // 만료일이 null이면 엔타이틀먼트가 없는 것으로 봄
    public boolean isPremium(final LocalDateTime now) {
        return isAfter(expiresAt, now) || isAfter(gracePeriodExpiresAt, now);
    }

    // 해지 예약 상태면 자동 갱신이 꺼진 것으로 봄
    public boolean isAutoRenewOff() {
        return unsubscribeDetectedAt != null;
    }

    private boolean isAfter(final LocalDateTime target, final LocalDateTime now) {
        return target != null && target.isAfter(now);
    }
}
