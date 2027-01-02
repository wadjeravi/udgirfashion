package com.texity.udgirfashion.media.controller;

import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.security.CurrentUserProvider;
import com.texity.udgirfashion.media.dto.PresignRequest;
import com.texity.udgirfashion.media.dto.PresignResponse;
import com.texity.udgirfashion.media.service.UploadAuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {

    private final UploadAuthService uploads;
    private final CurrentUserProvider users;

    public UploadController(UploadAuthService uploads, CurrentUserProvider users) {
        this.uploads = uploads;
        this.users = users;
    }

    @PostMapping("/presign")
    public ApiResponse<PresignResponse> presign(@Valid @RequestBody PresignRequest req) {
        return ApiResponse.ok(uploads.presign(users.get(), req));
    }
}
