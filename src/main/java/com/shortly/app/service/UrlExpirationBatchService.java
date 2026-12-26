package com.shortly.app.service;

import com.shortly.app.entity.Url;
import com.shortly.app.repository.UrlRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class UrlExpirationBatchService {
    private final UrlRepository urlRepository;

    public UrlExpirationBatchService(UrlRepository urlRepository) {
        this.urlRepository = urlRepository;
    }

    public record BatchResult(int count, List<String> keys) {}

    @Transactional
    public BatchResult deactivateNextBatch(Instant now) {
        List<Url> expired = urlRepository.findTop500ByExpiresAtBeforeAndActiveTrueOrderByIdAsc(now);
        List<String> keys = new ArrayList<>(expired.size() * 2);
        for (Url url : expired) {
            url.deactivate();
            keys.add(url.getShortCode());
            if (url.getCustomAlias() != null && !url.getCustomAlias().equals(url.getShortCode())) {
                keys.add(url.getCustomAlias());
            }
        }
        if (!expired.isEmpty()) {
            urlRepository.saveAll(expired);
        }
        return new BatchResult(expired.size(), keys);
    }
}
