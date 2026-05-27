package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.CmsResourceSlotUpsertRequest;
import com.example.hellokitty.adminconfig.repository.CmsResourceSlotRepository;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CMS 资源位业务入口。
 */
@Service
public class CmsResourceService {

    private final CmsResourceSlotRepository cmsResourceSlotRepository;

    public CmsResourceService(CmsResourceSlotRepository cmsResourceSlotRepository) {
        this.cmsResourceSlotRepository = cmsResourceSlotRepository;
    }

    @RateLimited(resource = "admin-config-cms-resource-list")
    public List<CmsResourceSlotView> listAll(String sceneType, String pageCode) {
        return cmsResourceSlotRepository.findAll(sceneType, pageCode);
    }

    @RateLimited(resource = "admin-config-cms-resource-active-list")
    public List<CmsResourceSlotView> listActive(String sceneType, String pageCode) {
        return cmsResourceSlotRepository.findActive(sceneType, pageCode);
    }

    @RateLimited(resource = "admin-config-cms-resource-detail")
    public CmsResourceSlotView detail(String slotCode) {
        return cmsResourceSlotRepository.findBySlotCode(slotCode)
                .orElseThrow(() -> new BizException("ADMIN_CMS_RESOURCE_NOT_FOUND", "CMS 资源位不存在"));
    }

    @RateLimited(resource = "admin-config-cms-resource-upsert")
    public CmsResourceSlotView upsert(CmsResourceSlotUpsertRequest request) {
        return cmsResourceSlotRepository.upsert(
                request.sceneType(),
                request.pageCode(),
                request.slotCode(),
                request.slotName(),
                request.imageUrl(),
                request.mobileImageUrl(),
                request.linkType(),
                request.linkTarget(),
                request.sortOrder(),
                request.status(),
                request.holidayAvailable(),
                request.startAt(),
                request.endAt(),
                request.description(),
                request.updatedBy()
        );
    }

    @RateLimited(resource = "admin-config-cms-resource-delete")
    public void delete(String slotCode) {
        cmsResourceSlotRepository.delete(slotCode);
    }

    @RateLimited(resource = "admin-config-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-admin-config-service", "UP");
    }
}
