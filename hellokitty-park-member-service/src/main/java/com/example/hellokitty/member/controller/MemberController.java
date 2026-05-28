package com.example.hellokitty.member.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.member.service.MemberService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 会员服务对 BFF 暴露的内部接口。
 */
@RestController
@RequestMapping("/api/member")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping("/status")
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(memberService.status());
    }

    @PostMapping("/crm/profile")
    public ApiResponse<CrmMemberProfileView> profile(@Valid @RequestBody CrmMemberIdentity identity) {
        return ApiResponse.ok(memberService.profile(identity));
    }

    @PostMapping("/crm/profile/save")
    public ApiResponse<CrmMemberProfileView> updateProfile(@Valid @RequestBody CrmMemberProfileSaveRequest request) {
        return ApiResponse.ok(memberService.updateProfile(request));
    }

    @PostMapping("/crm/center")
    public ApiResponse<CrmMemberCenterView> center(@Valid @RequestBody CrmMemberIdentity identity) {
        return ApiResponse.ok(memberService.center(identity));
    }

    @PostMapping("/crm/addresses")
    public ApiResponse<List<CrmMemberAddressView>> addresses(@Valid @RequestBody CrmMemberIdentity identity) {
        return ApiResponse.ok(memberService.addresses(identity));
    }
}
