package org.example.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.ai.AiAnalysisProvider;
import org.example.ai.AiAnalysisResult;
import org.example.ai.AssetFacts;
import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.example.domain.UserPlan;
import org.example.report.ReportAdapter;
import org.example.report.ReportEnvelope;
import org.example.report.ReportValidatorRegistry;
import org.example.report.ValidationException;
import org.example.metrics.CryptoGuardMetrics;
import org.example.repository.AssetReportRepository;
import org.example.util.AssetKeyNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class AssetReportService {

    private static final Logger log = LoggerFactory.getLogger(AssetReportService.class);
    private static final Duration STALE_LOCK_THRESHOLD = Duration.ofMinutes(10);
    
    private final AssetReportRepository repository;
    private final AssetKeyNormalizer normalizer;
    private final FreshnessEvaluator freshnessEvaluator;
    private final AiAnalysisProvider aiProvider;
    private final ObjectMapper objectMapper;
    private final ReportValidatorRegistry validatorRegistry;
    private final ReportAdapter reportAdapter;
    private final UsageService usageService;
    private final CryptoGuardMetrics metrics;
    private static final String DEFAULT_AI_MODEL = "gemini-2.5-flash-lite";

    public AssetReportService(
            AssetReportRepository repository, 
            AssetKeyNormalizer normalizer,
            FreshnessEvaluator freshnessEvaluator,
            AiAnalysisProvider aiProvider,
            ReportValidatorRegistry validatorRegistry,
            ReportAdapter reportAdapter,
            UsageService usageService,
            CryptoGuardMetrics metrics) {
        this.repository = repository;
        this.normalizer = normalizer;
        this.freshnessEvaluator = freshnessEvaluator;
        this.aiProvider = aiProvider;
        this.validatorRegistry = validatorRegistry;
        this.reportAdapter = reportAdapter;
        this.usageService = usageService;
        this.metrics = metrics;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Gets or creates an asset report with freshness evaluation and concurrency control.
     * 
     * Behavior:
     * - FRESH: No lock needed, return report, update lastAccessedAt (no quota check)
     * - STALE/EXPIRED: Check quota, try to acquire lock, process if acquired, return "processing" if not
     * - Non-existent: Check quota, create new report with FRESH status
     * 
     * @param assetKey The asset key
     * @param userId The user ID (for quota tracking)
     * @param plan The user's plan (for quota limits)
     * @param bypassQuota If true, skip quota checks (for schedulers)
     */
    @Transactional
    public Optional<ProcessingResult> getOrCreateReport(String assetKey, String userId, UserPlan plan, boolean bypassQuota) {
        String normalized = normalizer.normalize(assetKey);
        log.info("Normalized asset key: '{}' -> '{}'", assetKey, normalized);
        
        // Release stale locks first (safety measure)
        releaseStaleLocks();
        
        Optional<AssetReport> existing = repository.findByNormalizedKey(normalized);
        
        if (existing.isPresent()) {
            AssetReport report = existing.get();
            
            // Check for stale lock recovery
            if (report.isProcessing() && isLockStale(report)) {
                log.warn("Detected stale lock for asset: '{}', releasing it", normalized);
                releaseLockForReport(report, Instant.now());
                report = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared after lock release"));
            }
            
            ReportFreshness freshness = freshnessEvaluator.evaluateFreshness(report);
            log.info("Report found for normalized key: '{}', freshness: {}, processing: {}", 
                    normalized, freshness, report.isProcessing());
            
            // FRESH reports don't need processing (no quota check)
            if (freshness == ReportFreshness.FRESH) {
                report.setLastAccessedAt(Instant.now());
                report = repository.save(report);
                log.info("Updated lastAccessedAt for FRESH report, normalized key: '{}' (no quota consumed)", normalized);
                return Optional.of(new ProcessingResult(report, freshness, false, false, false));
            }
            
            // STALE or EXPIRED - need to check quota and acquire lock
            if (!bypassQuota) {
                // Check quota before processing
                if (!usageService.canConsume(userId, plan)) {
                    log.warn("Quota exceeded for user '{}' (plan: {}), asset: '{}'", userId, plan, normalized);
                    return Optional.of(new ProcessingResult(report, freshness, false, false, true));
                }
            } else {
                log.debug("Quota check bypassed for asset: '{}' (scheduler)", normalized);
            }
            
            if (report.isProcessing()) {
                log.info("Report is currently being processed by another request, normalized key: '{}'", normalized);
                return Optional.of(new ProcessingResult(report, freshness, false, true, false));
            }
            
            // Try to acquire lock
            Instant processingStart = Instant.now();
            int updateCount = repository.acquireProcessingLock(normalized, processingStart);
            
            if (updateCount == 0) {
                // Lock acquisition failed (race condition - another request got it)
                log.info("Failed to acquire lock (race condition), normalized key: '{}'", normalized);
                report = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared"));
                return Optional.of(new ProcessingResult(report, freshness, false, true, false));
            }
            
            // Lock acquired - this request becomes the processor
            log.info("Lock acquired for asset: '{}'", normalized);
            Instant lockAcquiredAt = Instant.now();
            
            try {
                // Consume quota before processing (if not bypassed)
                if (!bypassQuota) {
                    boolean consumed = usageService.consume(userId, plan);
                    if (!consumed) {
                        log.warn("Failed to consume quota for user '{}' (plan: {}), asset: '{}'", userId, plan, normalized);
                        releaseLockForReport(report, Instant.now());
                        return Optional.of(new ProcessingResult(report, freshness, false, false, true));
                    }
                    log.info("Quota consumed for user '{}' (plan: {}), asset: '{}'", userId, plan, normalized);
                }
                
                // Process using AI provider
                performProcessing(report, normalized);
                
                // Release lock and update report
                Instant now = Instant.now();
                releaseLockForReport(report, now);
                
                Duration processingDuration = Duration.between(lockAcquiredAt, now);
                log.info("Processing completed for asset: '{}', duration: {} ms", 
                        normalized, processingDuration.toMillis());
                
                // Reload report to get updated state
                AssetReport updatedReport = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared after processing"));
                
                // Update lastAccessedAt
                updatedReport.setLastAccessedAt(now);
                updatedReport = repository.save(updatedReport);
                
                ReportFreshness newFreshness = freshnessEvaluator.evaluateFreshness(updatedReport);
                return Optional.of(new ProcessingResult(updatedReport, newFreshness, true, false, false));
                
            } catch (Exception e) {
                log.error("Error during processing for asset: '{}', releasing lock", normalized, e);
                releaseLockForReport(report, Instant.now());

                AssetReport failedReport = repository.findByNormalizedKey(normalized)
                        .orElse(report);
                
                ReportFreshness failedFreshness = freshnessEvaluator.evaluateFreshness(failedReport);
                return Optional.of(new ProcessingResult(failedReport, failedFreshness, false, false, false));
            }
        }
        
        // Create new report with AI analysis
        // Check quota first (if not bypassed)
        if (!bypassQuota) {
            if (!usageService.canConsume(userId, plan)) {
                log.warn("Quota exceeded for user '{}' (plan: {}), cannot create new report for asset: '{}'", 
                        userId, plan, normalized);
                // Return empty to indicate quota exceeded (will be handled by controller)
                return Optional.empty();
            }
            
            // Consume quota
            boolean consumed = usageService.consume(userId, plan);
            if (!consumed) {
                log.warn("Failed to consume quota for user '{}' (plan: {}), cannot create new report for asset: '{}'", 
                        userId, plan, normalized);
                return Optional.empty();
            }
            log.info("Quota consumed for user '{}' (plan: {}), creating new report for asset: '{}'", 
                    userId, plan, normalized);
        } else {
            log.debug("Quota check bypassed for new report, asset: '{}' (scheduler)", normalized);
        }
        
        AssetReport newReport = new AssetReport();
        newReport.setAssetKey(assetKey);
        newReport.setNormalizedKey(normalized);
        
        String reportJson = generateReportJson(normalized);
        newReport.setReportJson(reportJson);
        
        // Try to extract metadata from envelope if it's valid
        try {
            ReportEnvelope envelope = ReportEnvelope.fromJsonString(reportJson);
            setReportMetadata(newReport, envelope.meta().analysisVersion(), envelope.meta().generatedAt());
        } catch (Exception e) {
            log.warn("Failed to extract metadata from report JSON for new asset: '{}'", normalized, e);
            // Continue without metadata (will be null, which is acceptable for legacy)
        }
        
        AssetReport saved = repository.save(newReport);
        log.info("Created new report for normalized key: '{}', freshness: FRESH", normalized);
        return Optional.of(new ProcessingResult(saved, ReportFreshness.FRESH, false, false, false));
    }

    /**
     * Refreshes a single asset report if lock can be acquired.
     * Used by scheduled jobs.
     * 
     * IMPORTANT: This method bypasses quota checks (schedulers don't consume user quota).
     * 
     * @param report The report to refresh
     * @return true if refresh was performed, false if skipped (locked or error)
     */
    @Transactional
    public boolean refreshReport(AssetReport report) {
        String normalizedKey = report.getNormalizedKey();
        
        // Skip if already processing
        if (report.isProcessing()) {
            log.debug("Skipping refresh for asset '{}' - already processing", normalizedKey);
            return false;
        }
        
        // Try to acquire lock
        Instant processingStart = Instant.now();
        int updateCount = repository.acquireProcessingLock(normalizedKey, processingStart);
        
        if (updateCount == 0) {
            log.debug("Skipping refresh for asset '{}' - could not acquire lock", normalizedKey);
            return false;
        }
        
        log.info("Scheduler: Lock acquired for asset '{}'", normalizedKey);
        Instant lockAcquiredAt = Instant.now();
        
        try {
            // Refresh the report using AI provider
            performRefresh(report, normalizedKey);
            
            // Release lock and update timestamp
            Instant now = Instant.now();
            releaseLockForReport(report, now);
            
            Duration refreshDuration = Duration.between(lockAcquiredAt, now);
            log.info("Scheduler: Refresh completed for asset '{}', duration: {} ms", 
                    normalizedKey, refreshDuration.toMillis());
            
            return true;
            
        } catch (Exception e) {
            log.error("Scheduler: Error during refresh for asset '{}', releasing lock", normalizedKey, e);
            releaseLockForReport(report, Instant.now());
            return false;
        }
    }

    /**
     * Performs the actual processing of the report using AI provider.
     * Validates and wraps analysis into envelope format before storing.
     */
    private void performProcessing(AssetReport report, String normalizedKey) {
        log.info("Processing report for asset: '{}' using AI provider", normalizedKey);
        
        var timer = metrics.startAiCallTimer();
        
        try {
            // Generate AI analysis
            AssetFacts facts = new AssetFacts(normalizedKey);
            AiAnalysisResult analysis = aiProvider.analyze(facts);
            
            log.info("AI analysis generated for asset: '{}', version: {}, generated at: {}", 
                    normalizedKey, analysis.analysisVersion(), analysis.generatedAt());
            
            // Convert payload to JsonNode for validation
            JsonNode reportData = objectMapper.valueToTree(analysis.payload());
            
            // Validate against schema
            var validator = validatorRegistry.getValidator(analysis.analysisVersion());
            validator.validate(reportData);
            log.debug("Report data validated successfully for asset: '{}'", normalizedKey);
            
            // Wrap into envelope and store
            ReportEnvelope envelope = ReportEnvelope.create(
                analysis.analysisVersion(),
                DEFAULT_AI_MODEL,  // TODO: Extract from AI provider if available
                analysis.generatedAt(),
                reportData
            );
            
            // Store envelope JSON
            report.setReportJson(envelope.toJsonString());
            
            // Store metadata in entity fields
            report.setAnalysisVersion(analysis.analysisVersion());
            report.setAiModel(DEFAULT_AI_MODEL);
            report.setAnalysisGeneratedAt(analysis.generatedAt());
            
            repository.save(report);
            log.info("Report stored with envelope format for asset: '{}'", normalizedKey);
            metrics.recordAiCall(true);
            
        } catch (ValidationException e) {
            // Validation failed - do not overwrite existing report
            log.error("AI output validation failed for asset: '{}': {}", normalizedKey, e.getMessage());
            metrics.recordAiCall(false);
            // Do not store anything, just throw to trigger lock release
            throw new RuntimeException("AI output validation failed: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("AI analysis failed for asset: '{}', error: {}", normalizedKey, e.getMessage(), e);
            metrics.recordAiCall(false);
            // Only store failure marker for non-validation errors (network, timeout, etc.)
            // Validation errors should preserve existing report
            if (!(e.getCause() instanceof ValidationException)) {
                String failureJson = createAiFailureJson(normalizedKey, e.getMessage());
                report.setReportJson(failureJson);
                repository.save(report);
            }
            throw new RuntimeException("AI analysis failed", e);
        } finally {
            metrics.recordAiCallDuration(timer);
        }
    }

    /**
     * Performs refresh of the report (for scheduler).
     * Updates report using AI provider with validation and envelope wrapping.
     */
    private void performRefresh(AssetReport report, String normalizedKey) {
        log.debug("Refreshing report for asset: '{}' using AI provider (scheduler)", normalizedKey);
        
        var timer = metrics.startAiCallTimer();
        
        try {
            // Generate AI analysis
            AssetFacts facts = new AssetFacts(normalizedKey);
            AiAnalysisResult analysis = aiProvider.analyze(facts);
            
            log.info("Scheduler: AI analysis generated for asset: '{}', version: {}", 
                    normalizedKey, analysis.analysisVersion());
            
            // Convert payload to JsonNode for validation
            JsonNode reportData = objectMapper.valueToTree(analysis.payload());
            
            // Validate against schema
            var validator = validatorRegistry.getValidator(analysis.analysisVersion());
            validator.validate(reportData);
            log.debug("Scheduler: Report data validated successfully for asset: '{}'", normalizedKey);
            
            // Wrap into envelope and store
            ReportEnvelope envelope = ReportEnvelope.create(
                analysis.analysisVersion(),
                DEFAULT_AI_MODEL,
                analysis.generatedAt(),
                reportData
            );
            
            // Store envelope JSON
            report.setReportJson(envelope.toJsonString());
            
            // Store metadata in entity fields
            report.setAnalysisVersion(analysis.analysisVersion());
            report.setAiModel(DEFAULT_AI_MODEL);
            report.setAnalysisGeneratedAt(analysis.generatedAt());
            
            repository.save(report);
            log.info("Scheduler: Report refreshed with envelope format for asset: '{}'", normalizedKey);
            metrics.recordAiCall(true);
            
        } catch (ValidationException e) {
            // Validation failed - do not overwrite existing report
            log.error("Scheduler: AI output validation failed for asset: '{}': {}", normalizedKey, e.getMessage());
            metrics.recordAiCall(false);
            // Do not store anything, just throw to trigger lock release
            throw new RuntimeException("AI output validation failed: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Scheduler: AI analysis failed for asset: '{}', error: {}", normalizedKey, e.getMessage(), e);
            metrics.recordAiCall(false);
            // Only store failure marker for non-validation errors
            // Validation errors should preserve existing report
            if (!(e.getCause() instanceof ValidationException)) {
                String failureJson = createAiFailureJson(normalizedKey, e.getMessage());
                report.setReportJson(failureJson);
                repository.save(report);
            }
            throw new RuntimeException("AI analysis failed", e);
        } finally {
            metrics.recordAiCallDuration(timer);
        }
    }

    /**
     * Generates report JSON for a new report using AI provider.
     * Validates and wraps into envelope format.
     */
    private String generateReportJson(String normalizedKey) {
        try {
            AssetFacts facts = new AssetFacts(normalizedKey);
            AiAnalysisResult analysis = aiProvider.analyze(facts);
            log.info("AI analysis generated for new asset: '{}', version: {}", 
                    normalizedKey, analysis.analysisVersion());
            
            // Convert payload to JsonNode for validation
            JsonNode reportData = objectMapper.valueToTree(analysis.payload());
            
            // Validate against schema
            try {
                var validator = validatorRegistry.getValidator(analysis.analysisVersion());
                validator.validate(reportData);
                log.debug("Report data validated successfully for new asset: '{}'", normalizedKey);
            } catch (ValidationException e) {
                log.error("AI output validation failed for new asset: '{}': {}", normalizedKey, e.getMessage());
                // Return failure JSON for new reports
                return createAiFailureJson(normalizedKey, "Validation failed: " + e.getMessage());
            }
            
            // Wrap into envelope
            ReportEnvelope envelope = ReportEnvelope.create(
                analysis.analysisVersion(),
                DEFAULT_AI_MODEL,
                analysis.generatedAt(),
                reportData
            );
            
            return envelope.toJsonString();
            
        } catch (ValidationException e) {
            log.error("Validation failed for new asset: '{}'", normalizedKey, e);
            return createAiFailureJson(normalizedKey, "Validation failed: " + e.getMessage());
        } catch (Exception e) {
            log.error("Failed to generate report JSON for asset: '{}', error: {}", normalizedKey, e.getMessage(), e);
            return createAiFailureJson(normalizedKey, e.getMessage());
        }
    }
    
    /**
     * Gets the analysis version and metadata for storing in entity fields.
     * Used when creating new reports.
     */
    private void setReportMetadata(AssetReport report, String analysisVersion, Instant generatedAt) {
        report.setAnalysisVersion(analysisVersion);
        report.setAiModel(DEFAULT_AI_MODEL);
        report.setAnalysisGeneratedAt(generatedAt);
    }

    private String createAiFailureJson(String normalizedKey, String errorMessage){
        try{
            var root = objectMapper.createObjectNode();
            root.put("asset", normalizedKey);
            root.put("status", "ai_failed");
            root.put("error", errorMessage);
            root.put("timestamp", Instant.now().toString());
            return objectMapper.writeValueAsString(root);
        }
        catch(Exception e){
            log.error("Failed to create AI failure JSON", e);
            return String.format(
                "{\"asset\":\"%s\",\"status\":\"ai_failed\",\"error\":\"%s\",\"timestamp\":\"%s\"}",
                normalizedKey, errorMessage.replace("\"", "\\\""), Instant.now()
            );
        }
    }


    private void releaseLockForReport(AssetReport report, Instant lastUpdatedAt) {
        repository.releaseProcessingLock(report.getNormalizedKey(), lastUpdatedAt);
    }

    private void releaseStaleLocks() {
        Instant staleThreshold = Instant.now().minus(STALE_LOCK_THRESHOLD);
        int released = repository.releaseStaleLocks(staleThreshold);
        if (released > 0) {
            log.warn("Released {} stale processing lock(s)", released);
        }
    }

    private boolean isLockStale(AssetReport report) {
        if (!report.isProcessing() || report.getProcessingStartedAt() == null) {
            return false;
        }
        Duration age = Duration.between(report.getProcessingStartedAt(), Instant.now());
        return age.compareTo(STALE_LOCK_THRESHOLD) >= 0;
    }

    public Optional<AssetReport> findByNormalizedKey(String normalizedKey) {
        return repository.findByNormalizedKey(normalizedKey);
    }

    /**
     * Result of report processing attempt
     */
    public record ProcessingResult(
        AssetReport report,
        ReportFreshness freshness,
        boolean wasProcessed,  // true if this request performed processing
        boolean isCurrentlyProcessing,  // true if another request is processing
        boolean quotaExceeded  // true if quota was exceeded
    ) {}
}