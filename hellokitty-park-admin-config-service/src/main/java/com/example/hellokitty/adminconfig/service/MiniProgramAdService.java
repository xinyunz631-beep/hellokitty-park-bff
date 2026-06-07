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
    public PageResult<MiniProgramAdPageView> pages(int page, int size) {
        return miniProgramAdRepository.findPages(page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-page-detail")
    public MiniProgramAdPageView page(String pageCode) {
        return miniProgramAdRepository.findPage(pageCode)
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
    public void updatePageStatus(String pageCode, MiniProgramAdPageStatusUpdateRequest request) {
        miniProgramAdRepository.updatePageStatus(pageCode, request.status(), request.updatedBy());
    }

    @RateLimited(resource = "admin-config-mini-program-ad-slot-list")
    public PageResult<MiniProgramAdSlotView> slots(String pageCode, int page, int size) {
        return miniProgramAdRepository.findSlots(pageCode, page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-slot-detail")
    public MiniProgramAdSlotView slot(String slotCode) {
        return miniProgramAdRepository.findSlot(slotCode)
                .orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-slot-upsert")
    public MiniProgramAdSlotView upsertSlot(MiniProgramAdSlotUpsertRequest request) {
        return miniProgramAdRepository.upsertSlot(
                request.pageCode(),
                request.slotCode(),
                request.slotName(),
                request.sortOrder(),
                request.status(),
                request.description(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-slot-status")
    public void updateSlotStatus(String slotCode, MiniProgramAdSlotStatusUpdateRequest request) {
        miniProgramAdRepository.updateSlotStatus(slotCode, request.status(), request.updatedBy());
    }

    @RateLimited(resource = "admin-config-mini-program-ad-list")
    public PageResult<MiniProgramAdView> ads(int page, int size) {
        return miniProgramAdRepository.findAds(page, size);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-page-aggregation")
    public MiniProgramAdPageAdsResponse pageAds(String pageCode) {
        return miniProgramAdRepository.findPageAds(pageCode, false);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-visible-page-aggregation")
    public MiniProgramAdPageAdsResponse visiblePageAds(String pageCode) {
        return miniProgramAdRepository.findPageAds(pageCode, true);
    }

    @RateLimited(resource = "admin-config-mini-program-ad-detail")
    public MiniProgramAdView ad(String adNo) {
        return miniProgramAdRepository.findAd(adNo)
                .orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在"));
    }

    @RateLimited(resource = "admin-config-mini-program-ad-visible-detail")
    public MiniProgramAdView visibleAd(String adNo) {
        return miniProgramAdRepository.findVisibleAd(adNo)
                .orElseThrow(() -> new BizException("MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-upsert")
    public MiniProgramAdView upsertAd(String adNo, MiniProgramAdUpsertRequest request) {
        return miniProgramAdRepository.upsertAd(
                adNo == null ? request.adNo() : adNo,
                request.pageCode(),
                request.slotCode(),
                request.title(),
                request.subtitle(),
                request.content(),
                request.richText(),
                request.imageUrl(),
                request.mobileImageUrl(),
                request.jumpType(),
                request.jumpTarget(),
                request.jumpMiniProgramAppId(),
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
    public void updateAdStatus(String adNo, MiniProgramAdStatusUpdateRequest request) {
        miniProgramAdRepository.updateAdStatus(adNo, request.status(), request.updatedBy());
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-ad-sort")
    public void sortAds(MiniProgramAdSortRequest request) {
        miniProgramAdRepository.sortAds(request.pageCode(), request.slotCode(), request.adNos(), request.updatedBy());
    }
}
