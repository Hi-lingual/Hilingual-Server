package org.sopt.timecapsule.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.sopt.common.config.BaseTimeEntity;
import org.sopt.user.domain.User;

import static org.sopt.timecapsule.domain.TimeCapsuleTableConstants.*;

@Entity
@Table(
        name = TABLE_TIME_CAPSULE,
        uniqueConstraints = {
                @UniqueConstraint(
                        name = UK_TIME_CAPSULE_USER_YEAR,
                        columnNames = {COLUMN_USER_ID, COLUMN_YEAR}
                )
        }
)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class TimeCapsule extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = COLUMN_USER_ID, nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = COLUMN_YEAR, nullable = false)
    private Integer year;

    @Column(name = COLUMN_CONTENT, nullable = false, length = CONTENT_MAX_LENGTH)
    private String content;

    public static TimeCapsule create(final User user, final int year, final String content) {
        return new TimeCapsule(null, user, year, content);
    }
}
