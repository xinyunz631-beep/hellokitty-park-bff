package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 面向小程序的会员 K 币接口。
 */
@Tag(name = "BFF 会员 K 币接口", description = "当前登录用户 K 币余额、流水和兑换")
@RestController
@RequestMapping("/api/bff/member/kcoin")
public class BffMemberKcoinController {

    private static final Logger log = LoggerFactory.getLogger(BffMemberKcoinController.class);
    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final MemberClient memberClient;
    private final ObjectMapper objectMapper;

    public BffMemberKcoinController(MemberClient memberClient, ObjectMapper objectMapper) {
        this.memberClient = memberClient;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/balance")
    @RateLimited(resource = "bff-member-kcoin-balance")
    @Operation(summary = "查询 K 币余额", description = "BFF 由 JWT 登录态推导当前用户，不接受前端传 memberNo/openId。")
    public ApiResponse<Map<String, Object>> balance(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.member.kcoin.balance platform={} appId={}", user.platform(), user.appId());
        return hideCurrentIdentity(memberResponse(
                () -> memberClient.kcoinBalance(identity(user)),
                "CRM_MEMBER_KCOIN_BALANCE_FAILED",
                "K 币余额服务暂不可用"
        ));
    }

    @GetMapping("/ledgers")
    @RateLimited(resource = "bff-member-kcoin-ledgers")
    @Operation(summary = "分页查询 K 币流水", description = "按当前登录用户查询积分/K 币流水。")
    public ApiResponse<PageResult<Map<String, Object>>> ledgers(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String bizType
    ) {
        log.info("bff.member.kcoin.ledgers page={} pageSize={} bizType={}", page, pageSize, bizType);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("identity", identity(user));
        payload.put("page", page);
        payload.put("pageSize", pageSize);
        payload.put("bizType", bizType);
        return memberResponse(
                () -> memberClient.kcoinLedgers(payload),
                "CRM_MEMBER_KCOIN_LEDGERS_FAILED",
                "K 币流水服务暂不可用"
        );
    }

    @PostMapping("/exchanges")
    @RateLimited(resource = "bff-member-kcoin-exchanges")
    @Operation(summary = "K 币兑换券商品", description = "服务端校验余额、库存和兑换配置后扣减 K 币并发放同源 CRM 券实例。")
    public ApiResponse<Map<String, Object>> exchange(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        Map<String, Object> payload = request == null ? new LinkedHashMap<>() : new LinkedHashMap<>(request);
        payload.keySet().removeIf(key -> key != null && key.matches("(?i)memberNo|memberId|openId|externalUserId|phone"));
        payload.put("identity", identity(user));
        log.info("bff.member.kcoin.exchange itemNo={} quantity={}", payload.get("itemNo"), payload.get("quantity"));
        return memberResponse(
                () -> memberClient.kcoinExchange(payload),
                "CRM_MEMBER_KCOIN_EXCHANGE_FAILED",
                "K 币兑换服务暂不可用"
        );
    }

    private ApiResponse<Map<String, Object>> hideCurrentIdentity(ApiResponse<Map<String, Object>> response) {
        if (response == null || response.data() == null) {
            return response;
        }
        Map<String, Object> sanitized = new LinkedHashMap<>(response.data());
        sanitized.remove("memberNo");
        sanitized.remove("memberId");
        sanitized.remove("openId");
        sanitized.remove("externalUserId");
        sanitized.remove("phone");
        return new ApiResponse<>(response.success(), response.code(), response.message(), sanitized);
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(user.platform().name(), user.appId(), user.externalUserId());
    }

    private <T> ApiResponse<T> memberResponse(
            Supplier<ApiResponse<T>> supplier,
            String fallbackCode,
            String fallbackMessage
    ) {
        try {
            return supplier.get();
        } catch (FeignException exception) {
            return upstreamFailure(exception, fallbackCode, fallbackMessage);
        }
    }

    private <T> ApiResponse<T> upstreamFailure(FeignException exception, String fallbackCode, String fallbackMessage) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), fallbackCode);
            String message = firstText(asString(response.get("message")), fallbackMessage);
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }
}
