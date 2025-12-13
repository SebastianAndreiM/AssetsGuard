package org.example.repository;

import org.example.domain.AssetReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AssetReportRepository extends JpaRepository<AssetReport, UUID> {
    
    Optional<AssetReport> findByNormalizedKey(String normalizedKey);
    
    boolean existsByNormalizedKey(String normalizedKey);
    
    List<AssetReport> findAll();

    /**
     * Atomically acquires a processing lock for an asset.
     * Only updates if processing = false (no lock currently held).
     * 
     * @param normalizedKey The normalized asset key
     * @param processingStartedAt The timestamp when processing started
     * @return Number of rows updated (1 = lock acquired, 0 = lock not acquired)
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AssetReport a SET a.processing = true, a.processingStartedAt = :processingStartedAt " +
           "WHERE a.normalizedKey = :normalizedKey AND a.processing = false")
    int acquireProcessingLock(@Param("normalizedKey") String normalizedKey, 
                              @Param("processingStartedAt") Instant processingStartedAt);

    /**
     * Releases a processing lock and updates lastUpdatedAt.
     * 
     * @param normalizedKey The normalized asset key
     * @param lastUpdatedAt The timestamp to set for lastUpdatedAt
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AssetReport a SET a.processing = false, a.processingStartedAt = null, a.lastUpdatedAt = :lastUpdatedAt " +
           "WHERE a.normalizedKey = :normalizedKey")
    void releaseProcessingLock(@Param("normalizedKey") String normalizedKey, 
                               @Param("lastUpdatedAt") Instant lastUpdatedAt);

    /**
     * Force releases stale processing locks (processing > 10 minutes old).
     * 
     * @param staleThreshold The timestamp threshold (10 minutes ago)
     * @return Number of locks released
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AssetReport a SET a.processing = false, a.processingStartedAt = null " +
           "WHERE a.processing = true AND a.processingStartedAt < :staleThreshold")
    int releaseStaleLocks(@Param("staleThreshold") Instant staleThreshold);

    /**
     * Deletes expired asset reports (lastAccessedAt > 24 hours ago).
     * 
     * @param expirationThreshold The timestamp threshold (24 hours ago)
     * @return Number of assets deleted
     */
    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM AssetReport a WHERE a.lastAccessedAt < :expirationThreshold")
    int deleteExpiredAssets(@Param("expirationThreshold") Instant expirationThreshold);
}