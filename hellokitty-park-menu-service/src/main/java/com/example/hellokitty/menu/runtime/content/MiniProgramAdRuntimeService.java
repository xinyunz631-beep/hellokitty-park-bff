package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeRequest;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeStateView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 小程序广告运行态只读服务。
 */
@Service
public class MiniProgramAdRuntimeService {

    private final MiniProgramAdRuntimeRepository miniProgramAdRuntimeRepository;

    public MiniProgramAdRuntimeService(MiniProgramAdRuntimeRepository miniProgramAdRuntimeRepository) {
        this.miniProgramAdRuntimeRepository = miniProgramAdRuntimeRepository;
    }

    @RateLimited(resource = "content-runtime-mini-program-ad-visible-page-aggregation")
    public MiniProgramAdPageAdsResponse visiblePageAds(String pageCode) {
        return miniProgramAdRuntimeRepository.findPageAds(pageCode, true);
    }

    @RateLimited(resource = "content-runtime-mini-program-ad-visible-slot-list")
    public List<MiniProgramAdView> visibleSlotAds(String slotCode) {
        return miniProgramAdRuntimeRepository.findVisibleSlotAds(slotCode);
    }

    @RateLimited(resource = "content-runtime-mini-program-ad-visible-detail")
    public MiniProgramAdView visibleAd(String adId) {
        return miniProgramAdRuntimeRepository.findVisibleAd(adId)
                .orElseThrow(() -> new com.example.hellokitty.common.error.BizException(
                        "MINI_PROGRAM_AD_NOT_VISIBLE",
                        "小程序广告不存在或不可见"
                ));
    }

    @RateLimited(resource = "content-runtime-mini-program-ad-like-state")
    public MiniProgramAdLikeStateView adLike(String adId, String userKey) {
        return miniProgramAdRuntimeRepository.findAdLikeState(adId, userKey);
    }

    @RateLimited(resource = "content-runtime-mini-program-ad-like-update")
    public MiniProgramAdLikeStateView updateAdLike(String adId, MiniProgramAdLikeRequest request) {
        return miniProgramAdRuntimeRepository.updateAdLike(adId, request);
    }
}
