package org.example.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.example.domain.ReportFreshness;
import org.example.repository.AssetReportRepository;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Custom metrics for CryptoGuard statistics-service.
 */
@Component
public class CryptoGuardMetrics {

    private final MeterRegistry registry;
    private final AtomicLong reportsInDb = new AtomicLong(0);

    public CryptoGuardMetrics(MeterRegistry registry, AssetReportRepository repository) {
        this.registry = registry;
        
        // Gauge for reports in DB
        Gauge.builder("cryptoguard_reports_in_db", reportsInDb, AtomicLong::get)
                .description("Number of asset reports in database")
                .register(registry);

        // Update gauge initially
        updateReportsCount(repository);
    }

    public void recordAiCall(boolean success) {
        Counter.builder("cryptoguard_ai_calls_total")
                .description("Total number of AI analysis calls")
                .tag("result", success ? "success" : "fail")
                .register(registry)
                .increment();
    }

    public void recordCacheHit(ReportFreshness freshness) {
        Counter.builder("cryptoguard_cache_hits_total")
                .description("Total number of cache hits by freshness")
                .tag("freshness", freshness.name())
                .register(registry)
                .increment();
    }

    public void recordFactSourceCall(String source, boolean success) {
        Counter.builder("cryptoguard_fact_source_calls_total")
                .description("Total number of fact source calls")
                .tag("source", source)
                .tag("result", success ? "success" : "fail")
                .register(registry)
                .increment();
    }

    public void recordSchedulerRun(String job) {
        Counter.builder("cryptoguard_scheduler_runs_total")
                .description("Total number of scheduler job runs")
                .tag("job", job)
                .register(registry)
                .increment();
    }

    public Timer.Sample startAiCallTimer() {
        return Timer.start(registry);
    }

    public void recordAiCallDuration(Timer.Sample sample) {
        sample.stop(Timer.builder("cryptoguard_ai_call_duration_ms")
                .description("AI call duration in milliseconds")
                .register(registry));
    }

    public Timer.Sample startFactCollectionTimer() {
        return Timer.start(registry);
    }

    public void recordFactCollectionDuration(Timer.Sample sample) {
        sample.stop(Timer.builder("cryptoguard_fact_collection_duration_ms")
                .description("Fact collection duration in milliseconds")
                .register(registry));
    }

    public void updateReportsCount(AssetReportRepository repository) {
        reportsInDb.set(repository.count());
    }
}
