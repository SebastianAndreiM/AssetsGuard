package org.example.domain;

/**
 * User subscription plan with associated AI call limits.
 */
public enum UserPlan {
    /**
     * Starter plan: 10 AI calls per month
     */
    STARTER(10),
    
    /**
     * Professional plan: unlimited AI calls
     */
    PROFESSIONAL(Integer.MAX_VALUE),
    
    /**
     * Enterprise plan: unlimited AI calls
     */
    ENTERPRISE(Integer.MAX_VALUE);
    
    private final int monthlyAiCallLimit;
    
    UserPlan(int monthlyAiCallLimit) {
        this.monthlyAiCallLimit = monthlyAiCallLimit;
    }
    
    /**
     * Returns the monthly AI call limit for this plan.
     * Returns Integer.MAX_VALUE for unlimited plans.
     */
    public int getMonthlyAiCallLimit() {
        return monthlyAiCallLimit;
    }
    
    /**
     * Checks if this plan has unlimited AI calls.
     */
    public boolean isUnlimited() {
        return monthlyAiCallLimit == Integer.MAX_VALUE;
    }
}

