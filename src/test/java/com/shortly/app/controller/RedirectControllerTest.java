package com.shortly.app.controller;

import com.shortly.app.service.AnalyticsService;
import com.shortly.app.service.UrlService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedirectControllerTest {
    private final UrlService urlService = mock(UrlService.class);
    private final AnalyticsService analyticsService = mock(AnalyticsService.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final RedirectController controller = new RedirectController(urlService, analyticsService, registry);

    @Test
    void returnsRedirectAndCountsRejectedAnalytics() {
        when(urlService.resolveRedirect("abc1234"))
                .thenReturn(new UrlService.ResolvedRedirect(42L, "https://example.com"));
        doThrow(new TaskRejectedException("queue full")).when(analyticsService)
                .recordClickAsync(eq(42L), any(), any(), any());

        var response = controller.redirect("abc1234", request);

        assertEquals(302, response.getStatusCode().value());
        assertEquals("https://example.com", response.getHeaders().getLocation().toString());
        assertEquals(1, registry.counter("shortly.analytics.clicks.dropped").count());
    }

    @Test
    void doesNotSwallowOtherFailures() {
        when(urlService.resolveRedirect("abc1234"))
                .thenReturn(new UrlService.ResolvedRedirect(42L, "https://example.com"));
        doThrow(new IllegalStateException("unexpected")).when(analyticsService)
                .recordClickAsync(eq(42L), any(), any(), any());

        assertThrows(IllegalStateException.class, () -> controller.redirect("abc1234", request));
        assertEquals(0, registry.counter("shortly.analytics.clicks.dropped").count());
    }
}
