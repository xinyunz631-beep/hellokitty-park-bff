package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUsageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ChangeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponHolding;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponPackageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelChangeRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.PointLedgerRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileCreateRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileLookupView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.StoreOption;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.TransactionRecord;
import com.example.hellokitty.adminconfig.repository.MemberAdminRepository;
import com.example.hellokitty.adminconfig.repository.MemberAdminRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    public PageResult<ProfileView> profiles(
            String keyword,
            String levelCode,
            String memberType,
            String memberSchemeId,
            String sourceChannel,
            Boolean legacyBound,
            String riskFlag,
            String status,
            int page,
            int size
    ) {
        return memberAdminRepository.findProfiles(keyword, levelCode, memberType, memberSchemeId, sourceChannel, legacyBound,
                riskFlag, status, null, null, null, null, null, null, null, null, null, null, null, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-list")
    public PageResult<ProfileView> profiles(
            String keyword,
            String levelCode,
            String memberType,
            String memberSchemeId,
            String sourceChannel,
            Boolean legacyBound,
            String riskFlag,
            String status,
            String registeredStartAt,
            String registeredEndAt,
            String lastPaidStartAt,
            String lastPaidEndAt,
            String joinStoreId,
            Boolean hasPhone,
            Boolean hasPurchasedTicket,
            Boolean hasPurchasedFastPass,
            Boolean hasPurchasedAnnualCard,
            String purchaseStartAt,
            String purchaseEndAt,
            int page,
            int size
    ) {
        return memberAdminRepository.findProfiles(keyword, levelCode, memberType, memberSchemeId, sourceChannel, legacyBound,
                riskFlag, status, registeredStartAt, registeredEndAt, lastPaidStartAt, lastPaidEndAt, joinStoreId,
                hasPhone, hasPurchasedTicket, hasPurchasedFastPass, hasPurchasedAnnualCard, purchaseStartAt, purchaseEndAt,
                page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-detail")
    public ProfileView profile(String memberNo) {
        return memberAdminRepository.findProfile(memberNo);
    }

    @RateLimited(resource = "admin-config-member-profile-coupon-holding-list")
    public PageResult<CouponHolding> profileCouponHoldings(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileCouponHoldings(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-coupon-package-list")
    public PageResult<CouponPackageRecord> profileCouponPackages(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileCouponPackages(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-transaction-list")
    public PageResult<TransactionRecord> profileTransactions(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileTransactions(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-level-change-list")
    public PageResult<LevelChangeRecord> profileLevelChanges(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileLevelChanges(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-growth-record-list")
    public PageResult<GrowthRecordView> profileGrowthRecords(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileGrowthRecords(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-points-record-list")
    public PageResult<PointLedgerRecord> profilePointsRecords(String memberNo, int page, int size) {
        return memberAdminRepository.findProfilePointsRecords(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-benefit-record-list")
    public PageResult<BenefitUsageRecord> profileBenefitRecords(String memberNo, int page, int size) {
        return memberAdminRepository.findProfileBenefitRecords(memberNo, page, size);
    }

    @RateLimited(resource = "admin-config-member-card-detail")
    public Map<String, Object> memberCard(String cardNo) {
        return memberAdminRepository.memberCard(cardNo);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-card-operation")
    public Map<String, Object> operateMemberCard(String cardNo, Map<String, Object> request) {
        return memberAdminRepository.operateMemberCard(cardNo, request);
    }

    @RateLimited(resource = "admin-config-member-card-balance-clear-preview")
    public Map<String, Object> previewMemberCardBalanceClear(String cardNo, Map<String, Object> request) {
        return memberAdminRepository.previewMemberCardBalanceClear(cardNo, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-card-balance-clear-confirm")
    public Map<String, Object> confirmMemberCardBalanceClear(String cardNo, Map<String, Object> request) {
        return memberAdminRepository.confirmMemberCardBalanceClear(cardNo, request);
    }

    @RateLimited(resource = "admin-config-member-profile-lookup")
    public ProfileLookupView lookupProfile(String keyword, String memberNo, String phoneCountryCode, String phone, String cardNo) {
        return memberAdminRepository.lookupProfile(keyword, memberNo, phoneCountryCode, phone, cardNo);
    }

    @RateLimited(resource = "admin-config-member-profile-phone-lookup")
    public Map<String, Object> lookupMemberPhone(String phone, String excludeMemberNo) {
        return memberAdminRepository.lookupMemberPhone(phone, excludeMemberNo);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-profile-create")
    public ProfileView createProfile(ProfileCreateRequest request) {
        return memberAdminRepository.createProfile(request);
    }

    @RateLimited(resource = "admin-config-member-store-list")
    public PageResult<StoreOption> stores(
            String keyword,
            String storeType,
            String scene,
            String status,
            String memberSchemeId,
            int page,
            int size
    ) {
        return memberAdminRepository.stores(keyword, storeType, scene, status, memberSchemeId, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-profile-export-create")
    public Map<String, Object> createProfileExport(Map<String, Object> request) {
        return memberAdminRepository.createProfileExport(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-profile-export-create")
    public Map<String, Object> createProfileExport(AdminConsoleUser user, Map<String, Object> request) {
        return memberAdminRepository.createProfileExport(withOperator(user, request));
    }

    @RateLimited(resource = "admin-config-member-profile-export-task-list")
    public PageResult<Map<String, Object>> profileExportTasks(
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return memberAdminRepository.profileExportTasks(keyword, status, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-member-profile-export-task-download")
    public Map<String, Object> downloadProfileExportTask(String taskId) {
        return memberAdminRepository.downloadProfileExportTask(taskId);
    }

    @RateLimited(resource = "admin-config-member-profile-export-task-file")
    public ExportFileDownload profileExportTaskFile(String taskId) {
        return memberAdminRepository.exportTaskFile(taskId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-export-create")
    public Map<String, Object> createExport(Map<String, Object> request) {
        return memberAdminRepository.createExport(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-export-create")
    public Map<String, Object> createExport(AdminConsoleUser user, Map<String, Object> request) {
        return memberAdminRepository.createExport(withOperator(user, request));
    }

    @RateLimited(resource = "admin-config-member-export-task-list")
    public PageResult<Map<String, Object>> exportTasks(
            String exportObject,
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return memberAdminRepository.exportTasks(exportObject, keyword, status, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-member-export-task-download")
    public Map<String, Object> downloadExportTask(String exportId) {
        return memberAdminRepository.downloadExportTask(exportId);
    }

    @RateLimited(resource = "admin-config-member-export-task-file")
    public ExportFileDownload exportTaskFile(String exportId) {
        return memberAdminRepository.exportTaskFile(exportId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-import-upload")
    public Map<String, Object> uploadImport(Map<String, Object> request) {
        return memberAdminRepository.uploadImport(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-import-upload-multipart")
    public Map<String, Object> uploadImport(
            String importType,
            String fileName,
            String contentType,
            Long fileSize,
            String operator,
            MultipartFile file
    ) {
        return memberAdminRepository.uploadImport(importType, fileName, contentType, fileSize, operator, file);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-import-submit")
    public Map<String, Object> submitImport(String taskId, Map<String, Object> request) {
        return memberAdminRepository.submitImport(taskId, request);
    }

    @RateLimited(resource = "admin-config-member-import-list")
    public PageResult<Map<String, Object>> imports(String keyword, String status, int page, int size) {
        return memberAdminRepository.imports(keyword, status, page, size);
    }

    @RateLimited(resource = "admin-config-member-import-errors")
    public PageResult<Map<String, Object>> importErrors(String taskId, int page, int size) {
        return memberAdminRepository.importErrors(taskId, page, size);
    }

    @RateLimited(resource = "admin-config-member-asset-adjustment-list")
    public PageResult<Map<String, Object>> assetAdjustments(String keyword, String status, int page, int size) {
        return memberAdminRepository.assetAdjustments(keyword, status, page, size);
    }

    @RateLimited(resource = "admin-config-member-asset-adjustment-detail")
    public Map<String, Object> assetAdjustment(String taskId) {
        return memberAdminRepository.assetAdjustment(taskId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-asset-adjustment-upload")
    public Map<String, Object> uploadAssetAdjustment(Map<String, Object> request) {
        return memberAdminRepository.uploadAssetAdjustment(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-asset-adjustment-upload-multipart")
    public Map<String, Object> uploadAssetAdjustment(
            Map<String, String> request,
            String fileName,
            String contentType,
            Long fileSize,
            MultipartFile file
    ) {
        return memberAdminRepository.uploadAssetAdjustment(request, fileName, contentType, fileSize, file);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-asset-adjustment-submit")
    public Map<String, Object> submitAssetAdjustment(String taskId, Map<String, Object> request) {
        return memberAdminRepository.submitAssetAdjustment(taskId, request);
    }

    @RateLimited(resource = "admin-config-member-asset-adjustment-errors")
    public PageResult<Map<String, Object>> assetAdjustmentErrors(String taskId, int page, int size) {
        return memberAdminRepository.assetAdjustmentErrors(taskId, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-profile-operation")
    public ProfileView operateProfile(String memberNo, ProfileOperationRequest request) {
        return memberAdminRepository.operateProfile(memberNo, request);
    }

    @RateLimited(resource = "admin-config-member-change-record-list")
    public PageResult<ChangeRecordView> changeRecords(
            String memberNo,
            String keyword,
            String changeType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return memberAdminRepository.changeRecords(memberNo, keyword, changeType, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-member-blacklist-list")
    public PageResult<BlacklistView> blacklist(String keyword, String status, int page, int size) {
        return memberAdminRepository.blacklist(keyword, status, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-blacklist-add")
    public ProfileView addBlacklist(BlacklistRequest request) {
        return memberAdminRepository.addBlacklist(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-blacklist-remove")
    public ProfileView removeBlacklist(String memberNo, BlacklistRequest request) {
        return memberAdminRepository.removeBlacklist(memberNo, request);
    }

    @RateLimited(resource = "admin-config-member-benefit-list")
    public PageResult<BenefitView> benefits(String keyword, String memberSchemeId, String publishStatus, int page, int size) {
        return memberAdminRepository.findBenefits(keyword, memberSchemeId, publishStatus, page, size);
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

    @Transactional
    @RateLimited(resource = "admin-config-member-benefit-grant")
    public BenefitView grantBenefit(String id, BenefitGrantRequest request, MultipartFile file) {
        return memberAdminRepository.grantBenefit(id, request, file);
    }

    @RateLimited(resource = "admin-config-member-level-list")
    public PageResult<LevelRuleView> levels(String keyword, String memberSchemeId, String publishStatus, int page, int size) {
        return memberAdminRepository.findLevels(keyword, memberSchemeId, publishStatus, page, size);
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
            String memberSchemeId,
            String schemeStatus,
            String publishStatus,
            int page,
            int size
    ) {
        return memberAdminRepository.findGrowthSchemes(keyword, memberSchemeId, schemeStatus, publishStatus, page, size);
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

    @RateLimited(resource = "admin-config-member-scheme-list")
    public PageResult<Map<String, Object>> schemes(String keyword, String schemeStatus, int page, int size) {
        return memberAdminRepository.schemes(keyword, schemeStatus, page, size);
    }

    @RateLimited(resource = "admin-config-member-scheme-detail")
    public Map<String, Object> scheme(String id) {
        return memberAdminRepository.scheme(id);
    }

    @RateLimited(resource = "admin-config-member-scheme-configuration")
    public Map<String, Object> schemeConfiguration(String id) {
        return memberAdminRepository.schemeConfiguration(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-scheme-create")
    public Map<String, Object> createScheme(Map<String, Object> request) {
        return memberAdminRepository.upsertScheme(null, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-member-scheme-update")
    public Map<String, Object> updateScheme(String id, Map<String, Object> request) {
        return memberAdminRepository.upsertScheme(id, request);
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
    public PageResult<EntryItemView> entries(String keyword, String itemType, String publishStatus, int page, int size) {
        return memberAdminRepository.findEntries(keyword, itemType, publishStatus, page, size);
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

    private Map<String, Object> withOperator(AdminConsoleUser user, Map<String, Object> request) {
        Map<String, Object> payload = new LinkedHashMap<>(request == null ? Map.of() : request);
        payload.put("operator", AdminConsoleOperators.operatorName(user));
        return payload;
    }
}
