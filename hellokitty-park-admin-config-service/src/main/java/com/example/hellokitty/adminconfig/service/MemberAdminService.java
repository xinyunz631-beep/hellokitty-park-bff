package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.repository.MemberAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理后台会员中心业务入口。
 */
@Service
public class MemberAdminService {

    private final MemberAdminRepository memberAdminRepository;

    public MemberAdminService(MemberAdminRepository memberAdminRepository) {
        this.memberAdminRepository = memberAdminRepository;
    }

    @RateLimited(resource = "admin-config-member-profile-list")
    public PageResult<ProfileView> profiles(String keyword, String status, int page, int size) {
        return memberAdminRepository.findProfiles(keyword, status, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-profile-operation")
    public ProfileView operateProfile(String memberNo, ProfileOperationRequest request) {
        return memberAdminRepository.operateProfile(memberNo, request);
    }

    @RateLimited(resource = "admin-config-member-benefit-list")
    public PageResult<BenefitView> benefits(String keyword, String publishStatus, int page, int size) {
        return memberAdminRepository.findBenefits(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-member-benefit-detail")
    public BenefitView benefit(String id) {
        return memberAdminRepository.findBenefit(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-benefit-create")
    public BenefitView createBenefit(BenefitUpsertRequest request) {
        return memberAdminRepository.upsertBenefit(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-benefit-update")
    public BenefitView updateBenefit(String id, BenefitUpsertRequest request) {
        return memberAdminRepository.upsertBenefit(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-benefit-grant")
    public BenefitView grantBenefit(String id, BenefitGrantRequest request) {
        return memberAdminRepository.grantBenefit(id, request);
    }

    @RateLimited(resource = "admin-config-member-level-list")
    public PageResult<LevelRuleView> levels(String keyword, String publishStatus, int page, int size) {
        return memberAdminRepository.findLevels(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-member-level-detail")
    public LevelRuleView level(String id) {
        return memberAdminRepository.findLevel(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-level-create")
    public LevelRuleView createLevel(LevelRuleUpsertRequest request) {
        return memberAdminRepository.upsertLevel(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-level-update")
    public LevelRuleView updateLevel(String id, LevelRuleUpsertRequest request) {
        return memberAdminRepository.upsertLevel(request);
    }

    @RateLimited(resource = "admin-config-member-growth-record-list")
    public PageResult<GrowthRecordView> growthRecords(String keyword, int page, int size) {
        return memberAdminRepository.findGrowthRecords(keyword, page, size);
    }

    @RateLimited(resource = "admin-config-member-growth-scheme-list")
    public PageResult<GrowthSchemeView> growthSchemes(
            String keyword,
            String schemeStatus,
            String publishStatus,
            int page,
            int size
    ) {
        return memberAdminRepository.findGrowthSchemes(keyword, schemeStatus, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-member-growth-scheme-detail")
    public GrowthSchemeView growthScheme(String id) {
        return memberAdminRepository.findGrowthScheme(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-growth-scheme-create")
    public GrowthSchemeView createGrowthScheme(GrowthSchemeUpsertRequest request) {
        return memberAdminRepository.upsertGrowthScheme(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-growth-scheme-update")
    public GrowthSchemeView updateGrowthScheme(String id, GrowthSchemeUpsertRequest request) {
        return memberAdminRepository.upsertGrowthScheme(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-growth-scheme-status")
    public GrowthSchemeView updateGrowthSchemeStatus(String id, GrowthSchemeStatusRequest request) {
        return memberAdminRepository.updateGrowthSchemeStatus(id, request);
    }

    @RateLimited(resource = "admin-config-member-code-list")
    public PageResult<CodeRecordView> codes(String keyword, int page, int size) {
        return memberAdminRepository.findCodes(keyword, page, size);
    }

    @RateLimited(resource = "admin-config-member-address-list")
    public PageResult<AddressRecordView> addresses(String keyword, int page, int size) {
        return memberAdminRepository.findAddresses(keyword, page, size);
    }

    @RateLimited(resource = "admin-config-member-entry-list")
    public PageResult<EntryItemView> entries(String keyword, String publishStatus, int page, int size) {
        return memberAdminRepository.findEntries(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-member-entry-detail")
    public EntryItemView entry(String id) {
        return memberAdminRepository.findEntry(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-entry-create")
    public EntryItemView createEntry(EntryItemUpsertRequest request) {
        return memberAdminRepository.upsertEntry(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-entry-update")
    public EntryItemView updateEntry(String id, EntryItemUpsertRequest request) {
        return memberAdminRepository.upsertEntry(request);
    }
}
