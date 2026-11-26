package com.example.hellokitty.member.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveRequest;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberFavoriteActionRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRecordView;
import com.example.hellokitty.common.crm.CrmMemberGrowthView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaIncrementRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaQueryRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaView;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.member.service.MemberService;
import com.example.hellokitty.member.service.MemberSubscribeQuotaService;
import com.example.hellokitty.member.service.PosKcoinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 会员服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Member 会员接口", description = "CRM 会员档案、会员中心、地址和老会员绑定")
@RestController
@RequestMapping("/api/member")
public class MemberController {

    private static final Logger log = LoggerFactory.getLogger(MemberController.class);

    private final MemberService memberService;

    private final PosKcoinService posKcoinService;

    private final MemberSubscribeQuotaService memberSubscribeQuotaService;

    public MemberController(
            MemberService memberService,
            PosKcoinService posKcoinService,
            MemberSubscribeQuotaService memberSubscribeQuotaService
    ) {
        this.memberService = memberService;
        this.posKcoinService = posKcoinService;
        this.memberSubscribeQuotaService = memberSubscribeQuotaService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询会员服务状态", description = "BFF 聚合模块状态时调用。")
    public ApiResponse<ModuleStatus> status() {
        log.info("member.http.status");
        return ApiResponse.ok(memberService.status());
    }

    /**
     * 查询或初始化当前小程序用户的会员档案。
     */
    @PostMapping("/crm/profile")
    @Operation(summary = "查询会员档案", description = "按小程序身份查询会员档案，不存在时初始化会员档案。")
    public ApiResponse<CrmMemberProfileView> profile(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.profile platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.profile(identity));
    }

    /**
     * 只查询当前小程序用户的会员档案，不存在时不初始化。
     */
    @PostMapping("/crm/profile/query")
    @Operation(summary = "查询会员档案", description = "按小程序身份查询会员档案，不存在时返回空数据，不初始化会员档案。")
    public ApiResponse<CrmMemberProfileView> findProfile(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.profile.query platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.findProfile(identity).orElse(null));
    }

    /**
     * 保存当前会员的资料信息。
     */
    @PostMapping("/crm/profile/save")
    @Operation(summary = "保存会员资料", description = "更新会员昵称、头像、生日等资料字段。")
    public ApiResponse<CrmMemberProfileView> updateProfile(@Valid @RequestBody CrmMemberProfileSaveRequest request) {
        log.info("member.crm.profile.save platform={} appId={}",
                request.identity().platform(), request.identity().appId());
        return ApiResponse.ok(memberService.updateProfile(request));
    }

    /**
     * 查询会员中心聚合数据。
     */
    @PostMapping("/crm/center")
    @Operation(summary = "查询会员中心", description = "返回会员档案、等级规则和当前等级权益。")
    public ApiResponse<CrmMemberCenterView> center(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.center platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.center(identity));
    }

    @PostMapping("/crm/growth")
    @Operation(summary = "查询成长值聚合", description = "返回小程序成长值首页和明细页共用的会员摘要、等级规则、规则说明和最近流水。")
    public ApiResponse<CrmMemberGrowthView> growth(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.growth platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.growth(identity));
    }

    @PostMapping("/crm/growth/records")
    @Operation(summary = "查询成长值流水", description = "返回当前会员的真实成长值流水，按发生时间倒序。")
    public ApiResponse<List<CrmMemberGrowthRecordView>> growthRecords(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.growth.records platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.growthRecords(identity));
    }

    /**
     * 查询会员地址列表。
     */
    @PostMapping("/crm/addresses")
    @Operation(summary = "查询会员地址列表", description = "按小程序身份查询当前会员的收货地址。")
    public ApiResponse<List<CrmMemberAddressView>> addresses(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.addresses platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.addresses(identity));
    }

    /**
     * 查询会员收藏列表。
     */
    @PostMapping("/crm/favorites")
    @Operation(summary = "查询会员收藏列表", description = "按小程序身份查询当前会员的收藏商品列表。")
    public ApiResponse<List<CrmMemberFavoriteView>> favorites(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.favorites platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.favorites(identity));
    }

    /**
     * 新增或更新会员地址。
     */
    @PostMapping("/crm/addresses/save")
    @Operation(summary = "保存会员地址", description = "新增或更新会员收货地址，保存后清理地址缓存。")
    public ApiResponse<CrmMemberAddressView> saveAddress(@Valid @RequestBody CrmMemberAddressSaveRequest request) {
        log.info("member.crm.addresses.save platform={} appId={} addressNo={}",
                request.identity().platform(), request.identity().appId(), request.address().addressNo());
        return ApiResponse.ok(memberService.saveAddress(request));
    }

    /**
     * 新增会员收藏。
     */
    @PostMapping("/crm/favorites/save")
    @Operation(summary = "保存会员收藏", description = "新增或恢复会员收藏商品，并同步 favorite_count。")
    public ApiResponse<CrmMemberFavoriteView> saveFavorite(@Valid @RequestBody CrmMemberFavoriteSaveRequest request) {
        log.info("member.crm.favorites.save platform={} appId={} productId={}",
                request.identity().platform(), request.identity().appId(), request.productId());
        return ApiResponse.ok(memberService.saveFavorite(request));
    }

    /**
     * 逻辑删除会员地址。
     */
    @PostMapping("/crm/addresses/delete")
    @Operation(summary = "删除会员地址", description = "按地址编号逻辑删除会员地址，并清理地址缓存。")
    public ApiResponse<Void> deleteAddress(@Valid @RequestBody CrmMemberAddressActionRequest request) {
        log.info("member.crm.addresses.delete platform={} appId={} addressNo={}",
                request.identity().platform(), request.identity().appId(), request.addressNo());
        memberService.deleteAddress(request);
        return ApiResponse.ok(null);
    }

    /**
     * 取消会员收藏。
     */
    @PostMapping("/crm/favorites/delete")
    @Operation(summary = "删除会员收藏", description = "按商品编号取消会员收藏，并同步 favorite_count。")
    public ApiResponse<Void> deleteFavorite(@Valid @RequestBody CrmMemberFavoriteActionRequest request) {
        log.info("member.crm.favorites.delete platform={} appId={} productId={}",
                request.identity().platform(), request.identity().appId(), request.productId());
        memberService.deleteFavorite(request);
        return ApiResponse.ok(null);
    }

    /**
     * 设置会员默认地址。
     */
    @PostMapping("/crm/addresses/default")
    @Operation(summary = "设置默认地址", description = "将指定地址设置为当前会员默认地址。")
    public ApiResponse<CrmMemberAddressView> setDefaultAddress(@Valid @RequestBody CrmMemberAddressActionRequest request) {
        log.info("member.crm.addresses.default platform={} appId={} addressNo={}",
                request.identity().platform(), request.identity().appId(), request.addressNo());
        return ApiResponse.ok(memberService.setDefaultAddress(request));
    }

    /**
     * 查询会员码展示数据。
     */
    @PostMapping("/crm/member-code")
    @Operation(summary = "查询会员码", description = "返回当前会员码及老会员绑定状态。")
    public ApiResponse<CrmMemberCodeView> memberCode(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.member-code platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.memberCode(identity));
    }

    /**
     * 反解小程序会员码，供 POS 兼容接口按扫码内容定位会员身份。
     */
    @PostMapping("/crm/member-code/resolve")
    @Operation(summary = "反解会员码", description = "供 thirdparty POS 兼容接口使用，将小程序会员码反解为内部会员身份。")
    public ApiResponse<CrmMemberCodeResolveView> resolveMemberCode(
            @Valid @RequestBody CrmMemberCodeResolveRequest request
    ) {
        log.info("member.crm.member-code.resolve");
        return ApiResponse.ok(memberService.resolveMemberCode(request));
    }

    /**
     * 按手机号绑定老会员档案。
     */
    @PostMapping("/crm/legacy-bind")
    @Operation(summary = "绑定老会员", description = "按手机号绑定老会员档案；日志不打印手机号。")
    public ApiResponse<CrmLegacyMemberBindView> bindLegacyMember(@Valid @RequestBody CrmLegacyMemberBindRequest request) {
        log.info("member.crm.legacy-bind platform={} appId={}",
                request.identity().platform(), request.identity().appId());
        return ApiResponse.ok(memberService.bindLegacyMember(request));
    }

    @PostMapping("/crm/kcoin/balance")
    @Operation(summary = "查询会员 K 币余额", description = "内部接口，由 BFF 注入当前用户身份。")
    public ApiResponse<Map<String, Object>> kcoinBalance(@Valid @RequestBody CrmMemberIdentity identity) {
        log.info("member.crm.kcoin.balance platform={} appId={}", identity.platform(), identity.appId());
        return ApiResponse.ok(memberService.kcoinBalance(identity));
    }

    @PostMapping("/crm/kcoin/ledgers")
    @Operation(summary = "分页查询会员 K 币流水", description = "内部接口，由 BFF 注入当前用户身份。")
    public ApiResponse<PageResult<Map<String, Object>>> kcoinLedgers(@RequestBody Map<String, Object> request) {
        log.info("member.crm.kcoin.ledgers");
        return ApiResponse.ok(memberService.kcoinLedgers(request));
    }

    @PostMapping("/crm/kcoin/exchanges")
    @Operation(summary = "会员 K 币兑换", description = "余额校验、库存扣减、流水和 CRM 券实例在同一事务内完成。")
    public ApiResponse<Map<String, Object>> kcoinExchange(@RequestBody Map<String, Object> request) {
        log.info("member.crm.kcoin.exchange itemNo={}", request == null ? null : request.get("itemNo"));
        return ApiResponse.ok(memberService.kcoinExchange(request));
    }

    @PostMapping("/crm/kcoin/pos/debit")
    @Operation(summary = "POS K 币扣款", description = "按订单和交易号幂等执行真实 K 币扣款，金额单位为分。")
    public ApiResponse<CrmPosKcoinTransactionView> debitPosKcoin(
            @Valid @RequestBody CrmPosKcoinTransactionRequest request
    ) {
        log.info("member.crm.kcoin.pos.debit orderNo={} transactionNo={}",
                request.orderNo(), request.transactionNo());
        return ApiResponse.ok(posKcoinService.debit(request));
    }

    @PostMapping("/crm/kcoin/pos/refund")
    @Operation(summary = "POS K 币退款", description = "按原订单净扣款上限幂等返还 K 币，金额单位为分。")
    public ApiResponse<CrmPosKcoinTransactionView> refundPosKcoin(
            @Valid @RequestBody CrmPosKcoinTransactionRequest request
    ) {
        log.info("member.crm.kcoin.pos.refund orderNo={} transactionNo={}",
                request.orderNo(), request.transactionNo());
        return ApiResponse.ok(posKcoinService.refund(request));
    }

    @PostMapping("/crm/subscribe-messages/quota/query")
    @Operation(summary = "查询订阅消息可用次数", description = "内部接口，按当前小程序身份与 templateId 列表查询剩余订阅次数。")
    public ApiResponse<CrmMemberSubscribeQuotaView> querySubscribeQuota(
            @Valid @RequestBody CrmMemberSubscribeQuotaQueryRequest request
    ) {
        log.info("member.crm.subscribe-quota.query platform={} appId={} templateCount={}",
                request.identity().platform(), request.identity().appId(), request.templateIds().size());
        return ApiResponse.ok(memberSubscribeQuotaService.queryQuota(request));
    }

    @PostMapping("/crm/subscribe-messages/quota/increment")
    @Operation(summary = "累加订阅消息可用次数", description = "内部接口，小程序授权成功后按 templateId 将当前用户的订阅次数 +1。")
    public ApiResponse<CrmMemberSubscribeQuotaView> incrementSubscribeQuota(
            @Valid @RequestBody CrmMemberSubscribeQuotaIncrementRequest request
    ) {
        log.info("member.crm.subscribe-quota.increment platform={} appId={} templateCount={} delta={}",
                request.identity().platform(), request.identity().appId(), request.templateIds().size(), request.delta());
        return ApiResponse.ok(memberSubscribeQuotaService.incrementQuota(request));
    }
}
