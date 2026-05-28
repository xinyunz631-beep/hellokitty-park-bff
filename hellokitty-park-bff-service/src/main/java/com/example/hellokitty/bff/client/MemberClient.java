package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 会员服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-member-service", path = "/api/member")
public interface MemberClient extends ModuleStatusClient {

    @PostMapping("/crm/profile")
    ApiResponse<CrmMemberProfileView> profile(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/profile/save")
    ApiResponse<CrmMemberProfileView> updateProfile(@RequestBody CrmMemberProfileSaveRequest request);

    @PostMapping("/crm/center")
    ApiResponse<CrmMemberCenterView> center(@RequestBody CrmMemberIdentity identity);

    @PostMapping("/crm/addresses")
    ApiResponse<List<CrmMemberAddressView>> addresses(@RequestBody CrmMemberIdentity identity);
}
