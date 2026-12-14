package com.isswu.backend.profile;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerCodeConverter;
import com.isswu.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "profile_triggers", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "trigger_code"}))
public class ProfileTrigger {

    private static final double DEFAULT_WEIGHT = 1.0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Convert(converter = TriggerCodeConverter.class)
    @Column(name = "trigger_code", nullable = false, length = 30)
    private TriggerCode triggerCode;

    @Column(nullable = false)
    private double weight;

    protected ProfileTrigger() {
    }

    public ProfileTrigger(User user, TriggerCode triggerCode) {
        this.user = user;
        this.triggerCode = triggerCode;
        this.weight = DEFAULT_WEIGHT;
    }

    void increaseWeight(double amount) {
        weight += amount;
    }

    Long getUserId() {
        return user.getId();
    }

    public TriggerCode getTriggerCode() {
        return triggerCode;
    }

    public double getWeight() {
        return weight;
    }
}
