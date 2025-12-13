package org.example.repository;

import org.example.domain.UserUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.Optional;

@Repository
public interface UserUsageRepository extends JpaRepository<UserUsage, Long> {
    
    /**
     * Finds usage record for a user in a specific period.
     */
    Optional<UserUsage> findByUserIdAndPeriod(String userId, YearMonth period);
    
    /**
     * Atomically increments AI calls used for a user in a period.
     * Returns the number of rows updated (should be 1 if successful, 0 if not found).
     */
    @Modifying
    @Query("UPDATE UserUsage u SET u.aiCallsUsed = u.aiCallsUsed + 1, u.lastUpdatedAt = CURRENT_TIMESTAMP " +
           "WHERE u.userId = :userId AND u.period = :period AND u.aiCallsUsed < u.aiCallsLimit")
    int incrementAiCallsUsed(@Param("userId") String userId, @Param("period") YearMonth period);
    
    /**
     * Resets usage for all users in old periods (for cleanup).
     */
    @Modifying
    @Query("DELETE FROM UserUsage u WHERE u.period < :cutoffPeriod")
    int deleteOldPeriods(@Param("cutoffPeriod") YearMonth cutoffPeriod);
}

