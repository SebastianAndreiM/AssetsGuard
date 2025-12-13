package org.example.service;

import org.example.domain.UserPlan;
import org.example.domain.UserUsage;
import org.example.repository.UserUsageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;

/**
 * Service for managing user usage quotas and consumption.
 * Thread-safe and transactionally safe.
 */
@Service
public class UsageService {
    
    private static final Logger log = LoggerFactory.getLogger(UsageService.class);
    
    private final UserUsageRepository repository;
    
    public UsageService(UserUsageRepository repository) {
        this.repository = repository;
    }
    
    /**
     * Checks if a user can consume quota for an AI call.
     * 
     * @param userId The user ID
     * @param plan The user's plan
     * @return true if user can consume, false if quota exceeded
     */
    @Transactional(readOnly = true)
    public boolean canConsume(String userId, UserPlan plan) {
        YearMonth currentPeriod = YearMonth.now();
        
        // Unlimited plans always return true
        if (plan.isUnlimited()) {
            log.debug("User '{}' has unlimited plan '{}', quota check passed", userId, plan);
            return true;
        }
        
        // Get or create usage record for current period
        UserUsage usage = getOrCreateUsage(userId, plan, currentPeriod);
        
        boolean canConsume = usage.canConsume();
        log.debug("Quota check for user '{}' (plan: {}, period: {}): used={}/{}, canConsume={}", 
                userId, plan, currentPeriod, usage.getAiCallsUsed(), usage.getAiCallsLimit(), canConsume);
        
        return canConsume;
    }
    
    /**
     * Consumes one AI call quota for a user.
     * This is atomic and thread-safe.
     * 
     * @param userId The user ID
     * @param plan The user's plan
     * @return true if consumption was successful, false if quota exceeded
     */
    @Transactional
    public boolean consume(String userId, UserPlan plan) {
        YearMonth currentPeriod = YearMonth.now();
        
        // Unlimited plans don't need tracking
        if (plan.isUnlimited()) {
            log.debug("User '{}' has unlimited plan '{}', skipping quota consumption", userId, plan);
            return true;
        }
        
        // Atomically increment usage (only if under limit)
        int updated = repository.incrementAiCallsUsed(userId, currentPeriod);
        
        if (updated == 0) {
            // Either record doesn't exist or quota exceeded
            // Try to get/create the record first
            UserUsage usage = getOrCreateUsage(userId, plan, currentPeriod);
            
            if (usage.isQuotaExceeded()) {
                log.warn("Quota exceeded for user '{}' (plan: {}, period: {}): used={}/{}", 
                        userId, plan, currentPeriod, usage.getAiCallsUsed(), usage.getAiCallsLimit());
                return false;
            }
            
            // Retry increment
            updated = repository.incrementAiCallsUsed(userId, currentPeriod);
            if (updated == 0) {
                log.error("Failed to increment usage for user '{}' even after creating record", userId);
                return false;
            }
        }
        
        log.info("Quota consumed for user '{}' (plan: {}, period: {})", userId, plan, currentPeriod);
        return true;
    }
    
    /**
     * Gets current usage information for a user.
     * 
     * @param userId The user ID
     * @param plan The user's plan
     * @return UserUsage record for current period, or null if unlimited
     */
    @Transactional(readOnly = true)
    public UserUsage getCurrentUsage(String userId, UserPlan plan) {
        YearMonth currentPeriod = YearMonth.now();
        
        if (plan.isUnlimited()) {
            // Return a synthetic record for unlimited plans
            UserUsage unlimited = new UserUsage();
            unlimited.setUserId(userId);
            unlimited.setPeriod(currentPeriod);
            unlimited.setAiCallsUsed(0);
            unlimited.setAiCallsLimit(Integer.MAX_VALUE);
            unlimited.setLastUpdatedAt(Instant.now());
            return unlimited;
        }
        
        return getOrCreateUsage(userId, plan, currentPeriod);
    }
    
    /**
     * Gets or creates a usage record for a user in a period.
     * Handles period changes (lazy reset).
     */
    @Transactional
    private UserUsage getOrCreateUsage(String userId, UserPlan plan, YearMonth period) {
        return repository.findByUserIdAndPeriod(userId, period)
                .orElseGet(() -> {
                    log.debug("Creating new usage record for user '{}' (plan: {}, period: {})", 
                            userId, plan, period);
                    UserUsage newUsage = new UserUsage();
                    newUsage.setUserId(userId);
                    newUsage.setPeriod(period);
                    newUsage.setAiCallsUsed(0);
                    newUsage.setAiCallsLimit(plan.getMonthlyAiCallLimit());
                    return repository.save(newUsage);
                });
    }
}

