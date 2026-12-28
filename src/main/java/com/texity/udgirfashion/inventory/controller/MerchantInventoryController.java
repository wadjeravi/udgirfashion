package com.texity.udgirfashion.inventory.controller;

import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.security.CurrentUserProvider;
import com.texity.udgirfashion.inventory.dto.BulkStockRequest;
import com.texity.udgirfashion.inventory.dto.BulkStockResult;
import com.texity.udgirfashion.inventory.service.BulkInventoryService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/merchants/me/inventory")
public class MerchantInventoryController {

    private final BulkInventoryService bulk;
    private final CurrentUserProvider users;

    public MerchantInventoryController(BulkInventoryService bulk, CurrentUserProvider users) {
        this.bulk = bulk;
        this.users = users;
    }

    @PutMapping
    public ApiResponse<BulkStockResult> updateJson(@Valid @RequestBody BulkStockRequest req) {
        return ApiResponse.ok(bulk.applyJson(users.requireMerchant(), req));
    }

    @PostMapping(path = "/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<BulkStockResult> updateCsv(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(bulk.applyCsv(users.requireMerchant(), file));
    }
}
