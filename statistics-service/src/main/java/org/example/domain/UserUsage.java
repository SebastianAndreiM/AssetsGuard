package org.example.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.YearMonth;

/**
 * Tracks user usage for AI calls per month.
 * One row per user per month.
 */
@Entity
@Table(name = "user_usage", indexes = {
    @Index(name = "idx_user_period", columnList = "userId,period", unique = true)
})
public class UserUsage {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 255)
    private String userId;
    
    @Column(nullable = false)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private YearMonth period;  // ex: 2025-01
    
    @Column(nullable = false)
    private Integer aiCallsUsed = 0;
    
    @Column(nullable = false)
    private Integer aiCallsLimit;
    
    @Column(nullable = false)
    private Instant lastUpdatedAt;
    
    @PrePersist
    protected void onCreate() {
        lastUpdatedAt = Instant.now();
        if (aiCallsUsed == null) {
            aiCallsUsed = 0;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        lastUpdatedAt = Instant.now();
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    public YearMonth getPeriod() {
        return period;
    }
    
    public void setPeriod(YearMonth period) {
        this.period = period;
    }
    
    public Integer getAiCallsUsed() {
        return aiCallsUsed;
    }
    
    public void setAiCallsUsed(Integer aiCallsUsed) {
        this.aiCallsUsed = aiCallsUsed;
    }
    
    public Integer getAiCallsLimit() {
        return aiCallsLimit;
    }
    
    public void setAiCallsLimit(Integer aiCallsLimit) {
        this.aiCallsLimit = aiCallsLimit;
    }
    
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    /**
     * Checks if the user has exceeded their quota.
     */
    public boolean isQuotaExceeded() {
        return aiCallsUsed >= aiCallsLimit;
    }
    
    /**
     * Checks if the user can make another AI call.
     */
    public boolean canConsume() {
        return !isQuotaExceeded();
    }
}

