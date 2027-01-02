package com.texity.udgirfashion.config;

import com.texity.udgirfashion.media.service.ImageKitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ImageKitProperties.class)
public class ImageKitConfig {
}
