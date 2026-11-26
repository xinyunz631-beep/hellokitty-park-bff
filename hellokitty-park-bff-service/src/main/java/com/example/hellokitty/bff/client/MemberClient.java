package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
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
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 会员服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-member-service", path = "/api/member")
public interface MemberClient extends ModuleStatusClient {

    @PostMapping("/crm/profile")
    ApiResponse<CrmMemberProfileView> profile(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/profile/query")
    ApiResponse<CrmMemberProfileView> findProfile(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/profile/save")
    ApiResponse<CrmMemberProfileView> updateProfile(@RequestBody CrmMemberProfileSaveRequest request);

    @PostMapping("/crm/center")
    ApiResponse<CrmMemberCenterView> center(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/growth")
    ApiResponse<CrmMemberGrowthView> growth(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/growth/records")
    ApiResponse<List<CrmMemberGrowthRecordView>> growthRecords(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/addresses")
    ApiResponse<List<CrmMemberAddressView>> addresses(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/favorites")
    ApiResponse<List<CrmMemberFavoriteView>> favorites(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/addresses/save")
    ApiResponse<CrmMemberAddressView> saveAddress(@RequestBody CrmMemberAddressSaveRequest request);

    @PostMapping("/crm/favorites/save")
    ApiResponse<CrmMemberFavoriteView> saveFavorite(@RequestBody CrmMemberFavoriteSaveRequest request);

    @PostMapping("/crm/addresses/delete")
    ApiResponse<Void> deleteAddress(@RequestBody CrmMemberAddressActionRequest request);

    @PostMapping("/crm/favorites/delete")
    ApiResponse<Void> deleteFavorite(@RequestBody CrmMemberFavoriteActionRequest request);

    @PostMapping("/crm/addresses/default")
    ApiResponse<CrmMemberAddressView> setDefaultAddress(@RequestBody CrmMemberAddressActionRequest request);

    @PostMapping("/crm/member-code")
    ApiResponse<CrmMemberCodeView> memberCode(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/legacy-bind")
    ApiResponse<CrmLegacyMemberBindView> bindLegacyMember(@RequestBody CrmLegacyMemberBindRequest request);

    @PostMapping("/crm/kcoin/balance")
    ApiResponse<Map<String, Object>> kcoinBalance(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/kcoin/ledgers")
    ApiResponse<PageResult<Map<String, Object>>> kcoinLedgers(@RequestBody Map<String, Object> request);

    @PostMapping("/crm/kcoin/exchanges")
    ApiResponse<Map<String, Object>> kcoinExchange(@RequestBody Map<String, Object> request);

    @GetMapping("/runtime/crm/entries/items/active")
    ApiResponse<List<CrmEntryConfigItemView>> activeCrmEntryItems(@RequestParam("itemType") String itemType);

    @GetMapping("/runtime/crm/entries/items/{itemNo}")
    ApiResponse<CrmEntryConfigItemView> crmEntryItem(@PathVariable("itemNo") String itemNo);

    @PostMapping("/crm/subscribe-messages/quota/query")
    ApiResponse<CrmMemberSubscribeQuotaView> querySubscribeQuota(
            @RequestBody CrmMemberSubscribeQuotaQueryRequest request
    );

    @PostMapping("/crm/subscribe-messages/quota/increment")
    ApiResponse<CrmMemberSubscribeQuotaView> incrementSubscribeQuota(
            @RequestBody CrmMemberSubscribeQuotaIncrementRequest request
    );
}
