package com.shopnexus.shared.config;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Retries event listeners that failed (e.g. Brevo or Elasticsearch briefly unavailable). Together with the JDBC
 * event publication registry this gives at-least-once delivery; all listeners are idempotent.
 */
@Component
class EventRetryJob {

    private static final Logger log = LoggerFactory.getLogger(EventRetryJob.class);

    private final FailedEventPublications failed;

    EventRetryJob(FailedEventPublications failed) {
        this.failed = failed;
    }

    @Scheduled(fixedDelayString = "${shopnexus.events.retry-interval:PT2M}", initialDelayString = "PT1M")
    void retry() {
        try {
            failed.resubmit(ResubmissionOptions.defaults().withMinAge(Duration.ofMinutes(1)).withBatchSize(100));
        } catch (RuntimeException e) {
            log.warn("Event resubmission failed: {}", e.getMessage());
        }
    }
}
