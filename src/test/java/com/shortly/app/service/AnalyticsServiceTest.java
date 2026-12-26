package com.shortly.app.service;

import com.shortly.app.repository.ClickEventRepository;
import com.shortly.app.repository.UrlRepository;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyLong;

class AnalyticsServiceTest {
    private final ClickEventRepository clicks = mock(ClickEventRepository.class);
    private final UrlRepository urls = mock(UrlRepository.class);
    private final AnalyticsService service = new AnalyticsService(clicks, urls, mock(GeolocationService.class));

    @Test
    void totalMatchesDailyCountsWithoutSeparateCountQuery() {
        when(urls.existsById(5L)).thenReturn(true);
        when(clicks.countGroupedByDate(5L)).thenReturn(List.of(
                new Object[]{Date.valueOf(LocalDate.of(2026, 1, 1)), 3L},
                new Object[]{Date.valueOf(LocalDate.of(2026, 1, 2)), 4L}));
        when(clicks.countGroupedByCountry(5L)).thenReturn(List.<Object[]>of(new Object[]{"US", 7L}));

        var result = service.getAnalytics(5L);

        assertEquals(7L, result.totalClicks());
        assertEquals(2, result.clicksByDate().size());
        verify(clicks, never()).countByUrl_Id(anyLong());
    }

    @Test
    void emptyHistoryHasZeroTotal() {
        when(urls.existsById(5L)).thenReturn(true);
        when(clicks.countGroupedByDate(5L)).thenReturn(List.of());
        when(clicks.countGroupedByCountry(5L)).thenReturn(List.of());

        assertEquals(0L, service.getAnalytics(5L).totalClicks());
    }
}
