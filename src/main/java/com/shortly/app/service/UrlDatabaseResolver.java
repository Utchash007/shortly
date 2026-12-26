package com.shortly.app.service;

import com.shortly.app.entity.Url;
import com.shortly.app.exception.UrlExpiredException;
import com.shortly.app.exception.UrlNotFoundException;
import com.shortly.app.repository.UrlRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UrlDatabaseResolver {
    private final UrlRepository urlRepository;
    private final UrlCacheService urlCacheService;

    public UrlDatabaseResolver(UrlRepository urlRepository, UrlCacheService urlCacheService) {
        this.urlRepository = urlRepository;
        this.urlCacheService = urlCacheService;
    }

    @Transactional(readOnly = true)
    public UrlService.ResolvedRedirect resolve(String codeOrAlias) {
        Url url = urlRepository.resolve(codeOrAlias)
                .orElseThrow(() -> new UrlNotFoundException("No URL exists for short code " + codeOrAlias));
        if (!url.isActive() || url.isExpired()) {
            throw new UrlExpiredException("This short URL has expired.");
        }
        urlCacheService.put(url.getShortCode(), new UrlCacheService.CachedUrl(
                url.getOriginalUrl(), url.getExpiresAt(), url.isActive(), url.getId()));
        return new UrlService.ResolvedRedirect(url.getId(), url.getOriginalUrl());
    }
}
