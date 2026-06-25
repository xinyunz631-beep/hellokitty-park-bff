package com.example.hellokitty.menu.runtime.cms;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CMS 资源位运行态只读服务。
 */
@Service
public class CmsResourceRuntimeService {

    private final CmsResourceRuntimeRepository cmsResourceRuntimeRepository;

    public CmsResourceRuntimeService(CmsResourceRuntimeRepository cmsResourceRuntimeRepository) {
        this.cmsResourceRuntimeRepository = cmsResourceRuntimeRepository;
    }

    @RateLimited(resource = "content-runtime-cms-resource-active-list")
    public List<CmsResourceSlotView> listActive(String sceneType, String pageCode) {
        return cmsResourceRuntimeRepository.findActive(sceneType, pageCode);
    }

    @RateLimited(resource = "content-runtime-cms-resource-detail")
    public CmsResourceSlotView detail(String slotCode) {
        return cmsResourceRuntimeRepository.findBySlotCode(slotCode)
                .orElseThrow(() -> new BizException("CMS_RESOURCE_NOT_FOUND", "CMS 资源位不存在"));
    }
}
