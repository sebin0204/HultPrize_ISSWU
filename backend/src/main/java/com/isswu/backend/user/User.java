package com.isswu.backend.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "guest_id", nullable = false, unique = true, length = 36)
    private UUID guestId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "custom_note", length = 200)
    private String customNote;

    @Column(name = "daily_impact")
    private Integer dailyImpact;

    protected User() {
    }

    public User(UUID guestId) {
        this.guestId = guestId;
    }

    /** 온보딩 답변을 통째로 바꿈. 없는 값은 null임. */
    public void updateOnboardingAnswers(String customNote, Integer dailyImpact) {
        this.customNote = customNote;
        this.dailyImpact = dailyImpact;
    }

    public String getCustomNote() {
        return customNote;
    }

    public Integer getDailyImpact() {
        return dailyImpact;
    }

    public Long getId() {
        return id;
    }

    public UUID getGuestId() {
        return guestId;
    }
}
