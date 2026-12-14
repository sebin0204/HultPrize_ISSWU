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

    /** 계정 정보. 게스트는 셋 다 null임. */
    @Column(length = 40)
    private String nickname;

    @Column(unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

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

    /**
     * 계정으로 바꿈. 프로필·검사 기록은 그대로 남고, 게스트 ID는 아무에게도 알려주지 않는 값으로 바꿔 끊음.
     */
    public void register(String nickname, String email, String passwordHash) {
        this.nickname = nickname;
        this.email = email;
        this.passwordHash = passwordHash;
        this.guestId = UUID.randomUUID();
    }

    /** 계정이면 true, 게스트면 false. */
    public boolean isRegistered() {
        return email != null;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getNickname() {
        return nickname;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Long getId() {
        return id;
    }

    public UUID getGuestId() {
        return guestId;
    }
}
