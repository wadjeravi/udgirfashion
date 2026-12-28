package com.texity.udgirfashion.media.service;

import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.media.dto.PresignRequest;
import com.texity.udgirfashion.media.dto.PresignResponse;
import com.texity.udgirfashion.merchant.service.MerchantQueryService;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Signs ImageKit uploads. ImageKit's signature can't limit file type, size or folder, so the add-image
 * API checks the real file again before saving it.
 */
@Service
public class UploadAuthService {

    private static final Duration VALID_FOR = Duration.ofMinutes(30);

    private final ImageKitProperties props;
    private final MerchantQueryService merchants;

    public UploadAuthService(ImageKitProperties props, MerchantQueryService merchants) {
        this.props = props;
        this.merchants = merchants;
    }

    public PresignResponse presign(CurrentUser user, PresignRequest req) {
        if (req.purpose() != PresignRequest.UploadPurpose.PRODUCT_IMAGE) {
            throw BusinessException.invalid("purpose", "NOT_SUPPORTED_YET", "Only PRODUCT_IMAGE uploads are available so far");
        }
        if (!"MERCHANT".equals(user.role()) || user.merchantId() == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        merchants.requireActive(user.merchantId());
        String type = req.contentType().toLowerCase(Locale.ROOT);
        if (!ImageRules.ALLOWED_TYPES.contains(type)) {
            throw BusinessException.invalid("contentType", "FILE_TYPE_NOT_ALLOWED", "Use a JPEG, PNG or WebP image");
        }
        if (req.sizeBytes() > ImageRules.MAX_IMAGE_BYTES) {
            throw BusinessException.invalid("sizeBytes", "FILE_TOO_LARGE", "Images can be at most 5 MB");
        }
        if (!props.configured()) {
            throw new BusinessException(ErrorCode.IMAGE_SERVICE_UNAVAILABLE, "ImageKit keys are not set");
        }
        String token = UUID.randomUUID().toString();
        long expire = Instant.now().plus(VALID_FOR).getEpochSecond();
        return new PresignResponse(props.uploadUrl(), props.publicKey(), token, expire, sign(token + expire),
                ImageRules.productFolder(user.merchantId()), ImageRules.MAX_IMAGE_BYTES);
    }

    /** ImageKit: signature = HMAC-SHA1(privateKey, token + expire), as lowercase hex. */
    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(props.privateKey().getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
