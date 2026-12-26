package com.shortly.app.integration;

import com.shortly.app.dto.CreateUrlRequest;
import com.shortly.app.service.UrlCacheService;
import com.shortly.app.service.UrlService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfDockerAvailable
class RedirectConnectionIntegrationTest extends AbstractIntegrationTest {

    @Test
    void onlyCacheMissesAcquireConnections(@Autowired UrlService urls,
                                           @Autowired UrlCacheService cache,
                                           @Autowired EntityManagerFactory factory) {
        var link = urls.createUrl(new CreateUrlRequest("https://example.com", "pool-test", null));
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long before = stats.getConnectCount();
            assertEquals(link.id(), urls.resolveRedirect(link.shortCode()).urlId());
            assertEquals(before, stats.getConnectCount());

            cache.evict(link.shortCode());
            assertEquals(link.id(), urls.resolveRedirect(link.shortCode()).urlId());
            assertTrue(stats.getConnectCount() > before);
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }
}
