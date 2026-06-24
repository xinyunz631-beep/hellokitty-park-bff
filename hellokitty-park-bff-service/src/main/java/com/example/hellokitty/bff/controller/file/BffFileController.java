package com.example.hellokitty.bff.controller.file;

import com.example.hellokitty.bff.file.BffImageUploadResponse;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.storage.BffFileStorageService;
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
 * 小程序文件上传接口。
 */
@Tag(name = "BFF 文件上传接口", description = "小程序图片上传")
@RestController
@RequestMapping("/api/bff/files")
public class BffFileController {

    private static final Logger log = LoggerFactory.getLogger(BffFileController.class);

    private final BffFileStorageService fileStorageService;

    public BffFileController(BffFileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传图片", description = "登录后上传图片，支持 JPEG、PNG、GIF、WebP，返回可直接展示的图片 URL。")
    @RateLimited(resource = "bff-file-image-upload")
    public ApiResponse<BffImageUploadResponse> uploadImage(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        log.info("bff.files.images.upload platform={} appId={} originalName={} declaredContentType={} declaredSize={}",
                user.platform(), user.appId(), file.getOriginalFilename(), file.getContentType(), file.getSize());
        return ApiResponse.ok(new BffImageUploadResponse(fileStorageService.uploadImage(file)));
    }
}
