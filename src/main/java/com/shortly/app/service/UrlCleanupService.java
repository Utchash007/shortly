package com.shortly.app.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class UrlCleanupService {
    private static final Logger logger = LoggerFactory.getLogger(UrlCleanupService.class);

    private final UrlExpirationBatchService batchService;
    private final UrlCacheService urlCacheService;

    public UrlCleanupService(UrlExpirationBatchService batchService, UrlCacheService urlCacheService) {
        this.batchService = batchService;
        this.urlCacheService = urlCacheService;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void deactivateExpiredUrls() {
        Instant now = Instant.now();
        int total = 0;
        while (true) {
            UrlExpirationBatchService.BatchResult batch = batchService.deactivateNextBatch(now);
            if (batch.count() == 0) {
                break;
            }
            urlCacheService.evict(batch.keys().toArray(String[]::new));
            total += batch.count();
        }
        logger.info("Deactivated {} expired URLs", total);
    }
}
