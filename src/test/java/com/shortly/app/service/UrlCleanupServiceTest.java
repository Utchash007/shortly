package com.shortly.app.service;

import com.shortly.app.entity.Url;
import com.shortly.app.repository.UrlRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UrlCleanupServiceTest {
    private final UrlRepository urls = mock(UrlRepository.class);
    private final UrlCacheService cache = mock(UrlCacheService.class);
    private final UrlExpirationBatchService batches = new UrlExpirationBatchService(urls);

    @Test
    void deactivatesAndReturnsKeysForCommittedBatch() {
        Url expired = Url.create("https://example.com", "expcode1", "other", Instant.now().minusSeconds(60));
        when(urls.findTop500ByExpiresAtBeforeAndActiveTrueOrderByIdAsc(any()))
                .thenReturn(List.of(expired));

        var result = batches.deactivateNextBatch(Instant.now());

        assertFalse(expired.isActive());
        verify(urls).saveAll(List.of(expired));
        org.junit.jupiter.api.Assertions.assertEquals(List.of("expcode1", "other"), result.keys());
        org.junit.jupiter.api.Assertions.assertEquals(1, result.count());
    }

    @Test
    void handlesMultipleBatchesAndEvictsAfterEach() {
        var batch = mock(UrlExpirationBatchService.class);
        when(batch.deactivateNextBatch(any()))
                .thenReturn(new UrlExpirationBatchService.BatchResult(1, List.of("one")))
                .thenReturn(new UrlExpirationBatchService.BatchResult(1, List.of("two")))
                .thenReturn(new UrlExpirationBatchService.BatchResult(0, List.of()));

        new UrlCleanupService(batch, cache).deactivateExpiredUrls();

        verify(cache).evict("one");
        verify(cache).evict("two");
    }

    @Test
    void skipsWritesWhenNothingExpired() {
        when(urls.findTop500ByExpiresAtBeforeAndActiveTrueOrderByIdAsc(any()))
                .thenReturn(List.of());

        new UrlCleanupService(batches, cache).deactivateExpiredUrls();

        verify(urls, never()).saveAll(anyList());
        verify(cache, never()).evict();
    }
}
