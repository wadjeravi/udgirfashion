package com.texity.udgirfashion.storage;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Generic upload/delete endpoints for ImageKit. Feature endpoints (e.g. product images)
 * should call {@link ImageKitService} directly and save fileId + filePath in their own table.
 */
@RestController
@RequestMapping("/api/images")
@Tag(name = "Images", description = "Upload and delete files in ImageKit")
public class ImageController {

    private final ImageKitService imageKitService;

    public ImageController(ImageKitService imageKitService) {
        this.imageKitService = imageKitService;
    }

    @Operation(summary = "Upload a file",
            description = "Stores the file under {rootFolder}/{folder}/{merchantId}. Save fileId and filePath from the response.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageResponse upload(@RequestPart("file") MultipartFile file,
                                @RequestParam ImageFolder folder,
                                @RequestParam Long merchantId) {
        ImageKitService.UploadResult result = imageKitService.upload(file, folder, merchantId);
        return new ImageResponse(
                result.fileId(),
                result.filePath(),
                imageKitService.url(result.filePath()),
                imageKitService.url(result.filePath(), "w-300,h-400"),
                result.width(),
                result.height(),
                result.size());
    }

    @Operation(summary = "Delete a file by its ImageKit fileId")
    @DeleteMapping("/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String fileId) {
        imageKitService.delete(fileId);
    }

    public record ImageResponse(
            String fileId,
            String filePath,
            String url,
            String thumbnailUrl,
            Integer width,
            Integer height,
            Long sizeBytes) {
    }
}
