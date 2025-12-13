package org.example.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "asset_reports", indexes = {
    @Index(name = "idx_normalized_key", columnList = "normalizedKey"),
    @Index(name = "idx_last_accessed", columnList = "lastAccessedAt")
})
public class AssetReport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String assetKey;

    @Column(nullable = false, unique = true, length = 255)
    private String normalizedKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reportJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant lastUpdatedAt;

    @Column(nullable = false)
    private Instant lastAccessedAt;

    @Column(nullable = false)
    private boolean processing = false;

    @Column
    private Instant processingStartedAt;

    @Column(length = 50)
    private String analysisVersion;  // ex: "v3", nullable for legacy reports

    @Column(length = 100)
    private String aiModel;  // ex: "gemini-2.5-flash-lite", nullable for legacy reports

    @Column
    private Instant analysisGeneratedAt;  // nullable for legacy reports

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        lastUpdatedAt = now;
        lastAccessedAt = now;
        processing = false;
    }

    @PreUpdate
    protected void onUpdate() {
        // Only update lastUpdatedAt if not currently processing (to avoid overwriting processingStartedAt updates)
        if (!processing) {
            lastUpdatedAt = Instant.now();
        }
    }

    // Getters and Setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getAssetKey() {
        return assetKey;
    }

    public void setAssetKey(String assetKey) {
        this.assetKey = assetKey;
    }

    public String getNormalizedKey() {
        return normalizedKey;
    }

    public void setNormalizedKey(String normalizedKey) {
        this.normalizedKey = normalizedKey;
    }

    public String getReportJson() {
        return reportJson;
    }

    public void setReportJson(String reportJson) {
        this.reportJson = reportJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }

    public Instant getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(Instant lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    public boolean isProcessing() {
        return processing;
    }

    public void setProcessing(boolean processing) {
        this.processing = processing;
    }

    public Instant getProcessingStartedAt() {
        return processingStartedAt;
    }

    public void setProcessingStartedAt(Instant processingStartedAt) {
        this.processingStartedAt = processingStartedAt;
    }

    public String getAnalysisVersion() {
        return analysisVersion;
    }

    public void setAnalysisVersion(String analysisVersion) {
        this.analysisVersion = analysisVersion;
    }

    public String getAiModel() {
        return aiModel;
    }

    public void setAiModel(String aiModel) {
        this.aiModel = aiModel;
    }

    public Instant getAnalysisGeneratedAt() {
        return analysisGeneratedAt;
    }

    public void setAnalysisGeneratedAt(Instant analysisGeneratedAt) {
        this.analysisGeneratedAt = analysisGeneratedAt;
    }
}