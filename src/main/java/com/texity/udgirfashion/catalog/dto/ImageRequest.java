package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Sent after the app has uploaded the file to ImageKit.
 * @param fileId       the fileId ImageKit returned
 * @param optionFilter null = all variants; {"color":"Red"} = red variants only
 */
public record ImageRequest(@NotBlank @Size(max = 100) String fileId,
                           @Size(max = 200) String altText,
                           Map<String, String> optionFilter) {
}
