package com.shortly.app.controller;

import com.shortly.app.service.AnalyticsService;
import com.shortly.app.service.UrlService;
import com.shortly.app.util.HttpRequestUtil;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Redirect endpoint resolving short codes and custom aliases.
 *
 * <p>The path pattern only matches code-safe characters so dotted system paths
 * such as {@code /favicon.ico} never reach the resolver. Click metadata is
 * handed to the analytics service without delaying the response.
 */
@RestController
@Tag(name = "Redirect", description = "Short code resolution")
public class RedirectController {

    private final UrlService urlService;
    private final AnalyticsService analyticsService;
    private final Counter droppedClicks;

    /**
     * Creates the controller with its service collaborators.
     *
     * @param urlService core shortening logic
     * @param analyticsService asynchronous click recording
     * @param meterRegistry metrics for rejected click submissions
     */
    public RedirectController(UrlService urlService, AnalyticsService analyticsService, MeterRegistry meterRegistry) {
        this.urlService = urlService;
        this.analyticsService = analyticsService;
        this.droppedClicks = meterRegistry.counter("shortly.analytics.clicks.dropped");
    }

    /**
     * Sends root visitors to the interactive API documentation.
     *
     * <p>Exact mapping takes precedence over {@code /{shortCode}}, so short
     * links are unaffected.
     *
     * @return 302 Found with a {@code Location} header to Swagger UI
     */
    @GetMapping("/")
    @Operation(summary = "Redirect to the API documentation")
    @ApiResponse(responseCode = "302", description = "Redirect to Swagger UI")
    public ResponseEntity<Void> root() {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/swagger-ui.html")).build();
    }

    /**
     * Redirects to the original URL for the given short code or alias.
     *
     * @param shortCode the lookup key from the path
     * @param request the current request, used for click metadata
     * @return 302 Found with a {@code Location} header
     */
    @GetMapping("/{shortCode:[a-zA-Z0-9-_]+}")
    @Operation(summary = "Redirect to the original URL")
    @ApiResponse(responseCode = "302", description = "Redirect to original URL")
    @ApiResponse(responseCode = "404", description = "Unknown short code")
    @ApiResponse(responseCode = "410", description = "Expired or deactivated link")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        UrlService.ResolvedRedirect resolved = urlService.resolveRedirect(shortCode);
        if (resolved.urlId() != null) {
            try {
                analyticsService.recordClickAsync(
                        resolved.urlId(),
                        HttpRequestUtil.getClientIp(request),
                        HttpRequestUtil.getUserAgent(request),
                        HttpRequestUtil.getReferrer(request));
            } catch (TaskRejectedException e) {
                droppedClicks.increment();
            }
        }
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(resolved.originalUrl())).build();
    }
}
