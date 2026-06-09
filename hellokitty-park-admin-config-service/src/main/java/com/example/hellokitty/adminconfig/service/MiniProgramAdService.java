package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdPageStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdPageUpsertRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSlotStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSlotUpsertRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSortRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdUpsertRequest;
import com.example.hellokitty.adminconfig.repository.MiniProgramAdRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageView;
import com.example.hellokitty.common.miniapp.MiniProgramAdSlotView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 小程序广告管理业务入口。
 */
@Service
public class MiniProgramAdService {

    private final MiniProgramAdRepository miniProgramAdRepository;

    public MiniProgramAdService(MiniProgramAdRepository miniProgramAdRepository) {
        this.miniProgramAdRepository = miniProgramAdRepository;
    }

    @RateLimited(resource = "admin-config-mini-program-ad-page-list")
    public PageResult<MiniProgramAdPageView> pages(String keyword, String pageCode, String status, int page, int size) {
        return miniProgramAdRepository.findPages(keyword, pageCode, status, page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-page-detail")
    public MiniProgramAdPageView page(String pageId) {
        return miniProgramAdRepository.findPage(pageId)
                .orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-page-upsert")
    public MiniProgramAdPageView upsertPage(MiniProgramAdPageUpsertRequest request) {
        return miniProgramAdRepository.upsertPage(
                request.pageCode(),
                request.pageName(),
                request.fieldConfig(),
                request.sortOrder(),
                request.status(),
                request.description(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-page-status")
    public void updatePageStatus(String pageId, MiniProgramAdPageStatusUpdateRequest request) {
        miniProgramAdRepository.updatePageStatus(pageId, request.status(), request.updatedBy());
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-page-delete")
    public void deletePage(String pageId) {
        miniProgramAdRepository.deletePage(pageId, "system");
    }

    @RateLimited(resource = "admin-config-mini-program-ad-slot-list")
    public PageResult<MiniProgramAdSlotView> slots(
            String keyword,
            String pageId,
            String pageCode,
            String status,
            int page,
            int size
    ) {
        return miniProgramAdRepository.findSlots(keyword, pageId, pageCode, status, page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-slot-detail")
    public MiniProgramAdSlotView slot(String slotId) {
        return miniProgramAdRepository.findSlot(slotId)
                .orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-slot-upsert")
    public MiniProgramAdSlotView upsertSlot(MiniProgramAdSlotUpsertRequest request) {
        return miniProgramAdRepository.upsertSlot(
                request.pageId(),
                request.pageCode(),
                request.slotCode(),
                request.slotName(),
                request.fieldConfig(),
                request.sortOrder(),
                request.status(),
                request.description(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-slot-status")
    public void updateSlotStatus(String slotId, MiniProgramAdSlotStatusUpdateRequest request) {
        miniProgramAdRepository.updateSlotStatus(slotId, request.status(), request.updatedBy());
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-slot-delete")
    public void deleteSlot(String slotId) {
        miniProgramAdRepository.deleteSlot(slotId, "system");
    }

    @RateLimited(resource = "admin-config-mini-program-ad-list")
    public PageResult<MiniProgramAdView> ads(
            String keyword,
            String pageId,
            String pageCode,
            String slotId,
            String status,
            int page,
            int size
    ) {
        return miniProgramAdRepository.findAds(keyword, pageId, pageCode, slotId, status, page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-page-aggregation")
    public MiniProgramAdPageAdsResponse pageAds(String pageCode) {
        return miniProgramAdRepository.findPageAds(pageCode, false);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-visible-page-aggregation")
    public MiniProgramAdPageAdsResponse visiblePageAds(String pageCode) {
        return miniProgramAdRepository.findPageAds(pageCode, true);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-visible-slot-list")
    public List<MiniProgramAdView> visibleSlotAds(String slotCode) {
        return miniProgramAdRepository.findVisibleSlotAds(slotCode);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-detail")
    public MiniProgramAdView ad(String adId) {
        return miniProgramAdRepository.findAd(adId)
                .orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在"));
    }

    @RateLimited(resource = "admin-config-mini-program-ad-visible-detail")
    public MiniProgramAdView visibleAd(String adId) {
        return miniProgramAdRepository.findVisibleAd(adId)
                .orElseThrow(() -> new BizException("MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-upsert")
    public MiniProgramAdView upsertAd(String adId, MiniProgramAdUpsertRequest request) {
        return miniProgramAdRepository.upsertAd(
                adId,
                request.adNo(),
                request.adCode(),
                request.adName(),
                request.pageCode(),
                request.slotId(),
                request.slotCode(),
                request.title(),
                request.subtitle(),
                request.content(),
                request.badgeText(),
                request.richText(),
                request.richTextHtml(),
                request.imageUrl(),
                request.mobileImageUrl(),
                request.backgroundImage(),
                request.materialImage(),
                request.iconImage(),
                request.jumpType(),
                request.jumpTarget(),
                request.jumpPath(),
                request.jumpMiniProgramAppId(),
                request.jumpAppId(),
                request.jumpUrl(),
                request.jumpCustomValue(),
                request.sortOrder(),
                request.status(),
                request.effectiveAt(),
                request.expiredAt(),
                request.description(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-status")
    public void updateAdStatus(String adId, MiniProgramAdStatusUpdateRequest request) {
        miniProgramAdRepository.updateAdStatus(adId, request.status(), request.updatedBy());
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-delete")
    public void deleteAd(String adId) {
        miniProgramAdRepository.deleteAd(adId, "system");
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-sort")
    public List<MiniProgramAdView> sortAds(MiniProgramAdSortRequest request) {
        List<String> orderedIds = request.orderedIds();
        if (orderedIds == null || orderedIds.isEmpty()) {
            orderedIds = request.adNos();
        }
        if (orderedIds == null || orderedIds.isEmpty()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PARAM_INVALID", "orderedIds 不能为空");
        }
        return miniProgramAdRepository.sortAds(
                request.pageId(),
                request.pageCode(),
                request.slotId(),
                request.slotCode(),
                orderedIds,
                StringUtils.hasText(request.updatedBy()) ? request.updatedBy() : "system"
        );
    }
}
