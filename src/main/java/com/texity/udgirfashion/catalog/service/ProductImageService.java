package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.dto.ImageRequest;
import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductImage;
import com.texity.udgirfashion.catalog.entity.ProductStatus;
import com.texity.udgirfashion.catalog.repository.ProductImageRepository;
import com.texity.udgirfashion.catalog.service.CategoryRules.CategoryContext;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.media.service.ImageKitClient;
import com.texity.udgirfashion.media.service.ImageKitClient.FileDetails;
import com.texity.udgirfashion.media.service.ImageRules;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Product images live in ImageKit. The app uploads the file, then calls "add image" with the fileId.
 * The real file is checked here (type, size, folder) because ImageKit's upload signature can't limit them.
 */
@Service
public class ProductImageService {

    private static final Logger log = LoggerFactory.getLogger(ProductImageService.class);

    private final ProductImageRepository images;
    private final ProductAccess access;
    private final CategoryRules categories;
    private final ImageKitClient imageKit;
    private final ListingRefresher listings;
    private final ProductViewService views;
    private final EntityManager em;

    public ProductImageService(ProductImageRepository images, ProductAccess access, CategoryRules categories,
                               ImageKitClient imageKit, ListingRefresher listings, ProductViewService views, EntityManager em) {
        this.images = images;
        this.access = access;
        this.categories = categories;
        this.imageKit = imageKit;
        this.listings = listings;
        this.views = views;
        this.em = em;
    }

    @Transactional
    public MerchantProductView add(CurrentUser user, long productId, ImageRequest req) {
        Product p = access.loadForWrite(user, productId);
        if (images.countByProductId(productId) >= ImageRules.MAX_IMAGES_PER_PRODUCT) {
            throw BusinessException.invalid("images", "IMAGE_LIMIT", "A product can have at most " + ImageRules.MAX_IMAGES_PER_PRODUCT + " images");
        }
        String fileId = req.fileId().trim();
        if (images.existsByImagekitFileId(fileId)) {
            throw BusinessException.invalid("fileId", "IMAGE_ALREADY_USED", "This file is already used by a product");
        }
        FileDetails file = imageKit.getFile(fileId)
                .orElseThrow(() -> BusinessException.invalid("fileId", "FILE_NOT_FOUND", "No uploaded file with this id"));
        if (!file.filePath().startsWith(ImageRules.productFolder(p.getMerchantId()) + "/")) {
            throw BusinessException.invalid("fileId", "FILE_NOT_OWNED", "This file was not uploaded for your store");
        }
        String mime = file.mime() == null ? "" : file.mime().toLowerCase(Locale.ROOT);
        if (!ImageRules.ALLOWED_TYPES.contains(mime)) {
            throw BusinessException.invalid("fileId", "FILE_TYPE_NOT_ALLOWED", "Use a JPEG, PNG or WebP image");
        }
        if (file.sizeBytes() > ImageRules.MAX_IMAGE_BYTES) {
            throw BusinessException.invalid("fileId", "FILE_TOO_LARGE", "Images can be at most 5 MB");
        }
        CategoryContext ctx = categories.load(p.getCategoryId()).orElseThrow(() -> BusinessException.notFound("Category"));
        List<ErrorDetail> errors = new ArrayList<>();
        Map<String, String> filter = ProductRules.optionFilter(ctx, req.optionFilter(), errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalid(errors);
        }
        int nextSort = images.findByProductIdOrderBySortOrderAscIdAsc(productId).stream()
                .mapToInt(ProductImage::getSortOrder).max().orElse(-1) + 1;
        ProductImage image = new ProductImage();
        image.setProductId(productId);
        image.setImagekitFileId(fileId);
        image.setFilePath(file.filePath());
        image.setSizeBytes(file.sizeBytes());
        image.setWidth(file.width());
        image.setHeight(file.height());
        image.setAltText(req.altText() == null || req.altText().isBlank() ? null : req.altText().trim());
        image.setOptionFilter(filter);
        image.setSortOrder(nextSort);
        images.saveAndFlush(image);
        listings.refreshPrimaryImage(productId);
        return reload(productId);
    }

    /** imageIds must list every image of the product exactly once. The first becomes the main image. */
    @Transactional
    public MerchantProductView reorder(CurrentUser user, long productId, List<Long> imageIds) {
        access.loadForWrite(user, productId);
        Map<Long, ProductImage> current = images.findByProductIdOrderBySortOrderAscIdAsc(productId).stream()
                .collect(Collectors.toMap(ProductImage::getId, Function.identity()));
        if (imageIds.size() != current.size() || !new HashSet<>(imageIds).equals(current.keySet())) {
            throw BusinessException.invalid("imageIds", "IMAGE_LIST_MISMATCH", "Send every image id of this product exactly once");
        }
        for (int i = 0; i < imageIds.size(); i++) {
            current.get(imageIds.get(i)).setSortOrder(i);
        }
        images.flush();
        listings.refreshPrimaryImage(productId);
        return reload(productId);
    }

    /** The file is removed from ImageKit only after the database change is committed. */
    @Transactional
    public MerchantProductView delete(CurrentUser user, long productId, long imageId) {
        Product p = access.loadForWrite(user, productId);
        ProductImage image = images.findByIdAndProductId(imageId, productId).orElseThrow(() -> BusinessException.notFound("Image"));
        if (p.getStatus() == ProductStatus.ACTIVE && images.countByProductId(productId) == 1) {
            throw new BusinessException(ErrorCode.PUBLISH_CHECKS_FAILED, null,
                    List.of(ErrorDetail.of("images", "NO_IMAGE", "A published product needs at least one image. Set it INACTIVE first")));
        }
        String fileId = image.getImagekitFileId();
        images.delete(image);
        images.flush();
        listings.refreshPrimaryImage(productId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    imageKit.deleteFile(fileId);
                } catch (RuntimeException e) {
                    log.warn("Could not delete ImageKit file {}: {}", fileId, e.getMessage());
                }
            }
        });
        return reload(productId);
    }

    private MerchantProductView reload(long productId) {
        em.flush();
        em.clear();
        return views.merchantView(productId);
    }
}
