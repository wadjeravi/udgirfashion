package com.texity.udgirfashion.media.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/** Calls the ImageKit REST API with the private key (HTTP Basic, key as user name, empty password). */
@Component
public class HttpImageKitClient implements ImageKitClient {

    private static final Logger log = LoggerFactory.getLogger(HttpImageKitClient.class);

    private final ImageKitProperties props;
    private final RestClient http;

    public HttpImageKitClient(ImageKitProperties props, RestClient.Builder builder) {
        this.props = props;
        this.http = builder.baseUrl(props.apiBaseUrl()).build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IkFile(String fileId, String filePath, Long size, String mime, Integer width, Integer height) {
    }

    @Override
    public Optional<FileDetails> getFile(String fileId) {
        try {
            IkFile f = http.get().uri("/files/{id}/details", fileId)
                    .header("Authorization", auth())
                    .retrieve()
                    .body(IkFile.class);
            if (f == null || f.filePath() == null) {
                return Optional.empty();
            }
            return Optional.of(new FileDetails(f.fileId(), f.filePath(), f.size() == null ? 0 : f.size(),
                    f.mime(), f.width(), f.height()));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return Optional.empty();
            }
            log.warn("ImageKit file lookup failed: HTTP {}", e.getStatusCode().value());
            throw new BusinessException(ErrorCode.IMAGE_SERVICE_UNAVAILABLE);
        } catch (RestClientException e) {
            log.warn("ImageKit file lookup failed: {}", e.getMessage());
            throw new BusinessException(ErrorCode.IMAGE_SERVICE_UNAVAILABLE);
        }
    }

    @Override
    public void deleteFile(String fileId) {
        http.delete().uri("/files/{id}", fileId).header("Authorization", auth()).retrieve().toBodilessEntity();
    }

    private String auth() {
        if (!props.configured()) {
            throw new BusinessException(ErrorCode.IMAGE_SERVICE_UNAVAILABLE, "ImageKit keys are not set");
        }
        String basic = Base64.getEncoder().encodeToString((props.privateKey() + ":").getBytes(StandardCharsets.UTF_8));
        return "Basic " + basic;
    }
}
