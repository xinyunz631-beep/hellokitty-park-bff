package com.example.hellokitty.member.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.member.repository.CrmMemberRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 会员业务入口。
 */
@Service
public class MemberService {

    private final CrmMemberRepository crmMemberRepository;

    public MemberService(CrmMemberRepository crmMemberRepository) {
        this.crmMemberRepository = crmMemberRepository;
    }

    @RateLimited(resource = "member-service-crm-profile")
    public CrmMemberProfileView profile(CrmMemberIdentity identity) {
        return crmMemberRepository.findOrCreateProfile(identity);
    }

    @RateLimited(resource = "member-service-crm-profile-query")
    public Optional<CrmMemberProfileView> findProfile(CrmMemberIdentity identity) {
        return crmMemberRepository.findProfile(identity);
    }

    @RateLimited(resource = "member-service-crm-profile-update")
    public CrmMemberProfileView updateProfile(CrmMemberProfileSaveRequest request) {
        return crmMemberRepository.updateProfile(request.identity(), request.profile());
    }

    @RateLimited(resource = "member-service-crm-center")
    public CrmMemberCenterView center(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = crmMemberRepository.findOrCreateProfile(identity);
        List<CrmMemberLevelRuleView> levels = crmMemberRepository.findActiveLevels();
        List<CrmMemberBenefitView> benefits = crmMemberRepository.findActiveBenefits(profile.levelCode());
        return new CrmMemberCenterView(profile, levels, benefits);
    }

    @RateLimited(resource = "member-service-crm-addresses")
    public List<CrmMemberAddressView> addresses(CrmMemberIdentity identity) {
        return crmMemberRepository.findAddresses(identity);
    }

    @RateLimited(resource = "member-service-crm-address-save")
    public CrmMemberAddressView saveAddress(CrmMemberAddressSaveRequest request) {
        return crmMemberRepository.saveAddress(request);
    }

    @RateLimited(resource = "member-service-crm-address-delete")
    public void deleteAddress(CrmMemberAddressActionRequest request) {
        crmMemberRepository.deleteAddress(request);
    }

    @RateLimited(resource = "member-service-crm-address-default")
    public CrmMemberAddressView setDefaultAddress(CrmMemberAddressActionRequest request) {
        return crmMemberRepository.setDefaultAddress(request);
    }

    @RateLimited(resource = "member-service-crm-member-code")
    public CrmMemberCodeView memberCode(CrmMemberIdentity identity) {
        return crmMemberRepository.memberCode(identity);
    }

    @RateLimited(resource = "member-service-crm-legacy-bind")
    public CrmLegacyMemberBindView bindLegacyMember(CrmLegacyMemberBindRequest request) {
        return crmMemberRepository.bindLegacyMember(request);
    }

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "member-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-member-service", "UP");
    }
}
