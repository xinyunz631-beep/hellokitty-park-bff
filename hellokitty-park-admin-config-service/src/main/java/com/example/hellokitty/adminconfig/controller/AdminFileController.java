package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.AdminFileUploadResponse;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.storage.AdminFileStorageService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理平台文件上传接口。
 */
@Tag(name = "后台文件管理", description = "管理平台图片上传")
@RestController
@RequestMapping("/api/admin-config/files")
public class AdminFileController {

    private static final Logger log = LoggerFactory.getLogger(AdminFileController.class);

    private final AdminFileStorageService fileStorageService;

    public AdminFileController(AdminFileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "上传管理平台图片",
            description = "支持 JPEG、PNG、GIF、WebP，最大 10MB；返回可直接保存到业务配置的公开 URL。"
    )
    @RateLimited(resource = "admin-config-http-file-image-upload")
    public ApiResponse<AdminFileUploadResponse> uploadImage(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        log.info(
                "管理平台上传图片 accountNo={} originalName={} declaredContentType={} declaredSize={}",
                user.accountNo(),
                file.getOriginalFilename(),
                file.getContentType(),
                file.getSize()
        );
        return ApiResponse.ok(fileStorageService.uploadImage(file));
    }
}
