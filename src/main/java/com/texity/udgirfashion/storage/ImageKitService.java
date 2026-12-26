package com.texity.udgirfashion.storage;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Uploads, deletes and builds URLs for files stored in ImageKit, using its REST API.
 * Save {@link UploadResult#fileId()} (needed to delete) and {@link UploadResult#filePath()}
 * (needed to build URLs) in the database, e.g. product_image.imagekit_file_id / file_path.
 */
@Service
public class ImageKitService {

    private static final Logger log = LoggerFactory.getLogger(ImageKitService.class);

    private static final String UPLOAD_BASE_URL = "https://upload.imagekit.io/api/v1";
    private static final String API_BASE_URL = "https://api.imagekit.io/v1";

    private final ImageKitProperties props;
    private final RestClient uploadClient;
    private final RestClient apiClient;

    public ImageKitService(RestClient.Builder builder, ImageKitProperties props) {
        this.props = props;
        // ImageKit uses Basic auth: private key as the username, empty password.
        String auth = "Basic " + Base64.getEncoder()
                .encodeToString((nullToEmpty(props.privateKey()) + ":").getBytes(StandardCharsets.UTF_8));
        this.uploadClient = builder.clone().baseUrl(UPLOAD_BASE_URL).defaultHeader("Authorization", auth).build();
        this.apiClient = builder.clone().baseUrl(API_BASE_URL).defaultHeader("Authorization", auth).build();
    }

    /**
     * Uploads a file to {rootFolder}/{folder}/{ownerId}. ImageKit adds a unique suffix to the file name.
     * This API is specifically for MERCHANT
     * @param ownerId id of the owning row (product id, category id, ...); may be null for no sub-folder
     */
    public UploadResult upload(MultipartFile file, ImageFolder folder, Long ownerId) {
        // TODO once the entities, repositories are in place need to save the fileId and urls into the respective tables
        // Such product_images urls into the product table
        requireConfigured();
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty");
        }
        if (!folder.accepts(file.getContentType())) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Type " + file.getContentType() + " is not allowed for " + folder.path()
                            + ". Allowed: " + folder.allowedContentTypes());
        }

        String targetFolder = folderPath(folder, ownerId);
        String fileName = safeFileName(file.getOriginalFilename());

        // Plain multipart form (MultipartBodyBuilder needs Reactive Streams, which MVC apps don't have).
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentDisposition(ContentDisposition.formData().name("file").filename(fileName).build());
        fileHeaders.setContentType(MediaType.parseMediaType(file.getContentType()));

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new HttpEntity<>(file.getResource(), fileHeaders));
        body.add("fileName", fileName);
        body.add("folder", targetFolder);
        body.add("useUniqueFileName", "true");

        try {
            UploadResult result = uploadClient.post()
                    .uri("/files/upload")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(UploadResult.class);
            log.debug("Uploaded {} to ImageKit as {}", fileName, result != null ? result.filePath() : null);
            return result;
        } catch (RestClientResponseException e) {
            log.warn("ImageKit upload failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image upload failed", e);
        } catch (RestClientException e) {
            log.warn("ImageKit upload failed", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image upload failed", e);
        }
    }

    /** Deletes a file by its ImageKit fileId. A file that is already gone is treated as deleted. */
    public void delete(String fileId) {
        requireConfigured();
        try {
            apiClient.delete().uri("/files/{fileId}", fileId).retrieve().toBodilessEntity();
            log.debug("Deleted ImageKit file {}", fileId);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                log.debug("ImageKit file {} was already deleted", fileId);
                return;
            }
            log.warn("ImageKit delete failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image delete failed", e);
        } catch (RestClientException e) {
            log.warn("ImageKit delete failed", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Image delete failed", e);
        }
    }

    /** Full-size URL, e.g. https://ik.imagekit.io/your_id/dev/products/12/abc.jpg */
    public String url(String filePath) {
        return url(filePath, null);
    }

    /**
     * URL with an on-the-fly transformation, e.g. url(path, "w-300,h-400") gives
     * https://ik.imagekit.io/your_id/tr:w-300,h-400/dev/products/12/abc.jpg
     */
    public String url(String filePath, String transformation) {
        String path = filePath.startsWith("/") ? filePath : "/" + filePath;
        if (transformation == null || transformation.isBlank()) {
            return props.urlEndpoint() + path;
        }
        return props.urlEndpoint() + "/tr:" + transformation + path;
    }

    private String folderPath(ImageFolder folder, Long ownerId) {
        String path = props.rootFolder() + "/" + folder.path();
        return ownerId != null ? path + "/" + ownerId : path;
    }

    private void requireConfigured() {
        if (!props.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "ImageKit is not configured: set IMAGEKIT_URL_ENDPOINT and IMAGEKIT_PRIVATE_KEY");
        }
    }

    /** Keeps letters, digits, dot, dash and underscore; ImageKit rejects some other characters. */
    private static String safeFileName(String original) {
        String name = (original == null || original.isBlank()) ? "file" : original;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return name.isBlank() ? "file" : name;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    /** The parts of ImageKit's upload response we use. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UploadResult(
            String fileId,
            String name,
            String filePath,
            String url,
            String thumbnailUrl,
            String fileType,
            Integer width,
            Integer height,
            Long size) {
    }
}
