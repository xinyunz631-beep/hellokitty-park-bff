package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaIncrementRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaQueryRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaView;
import com.example.hellokitty.common.error.BizException;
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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 面向小程序的订阅消息可用次数查询与累加接口。
 */
@Tag(name = "BFF 会员订阅消息接口", description = "按 templateId 检查当前用户订阅消息可用次数，以及授权成功后次数 +1")
@RestController
@RequestMapping("/api/bff/member/subscribe-messages")
public class BffMemberSubscribeMessageController {

    private static final Logger log = LoggerFactory.getLogger(BffMemberSubscribeMessageController.class);
    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };
    private static final int MAX_TEMPLATE_IDS = 20;

    private final MemberClient memberClient;
    private final ObjectMapper objectMapper;

    public BffMemberSubscribeMessageController(MemberClient memberClient, ObjectMapper objectMapper) {
        this.memberClient = memberClient;
        this.objectMapper = objectMapper;
    }

    /**
     * 按 templateId（支持单个或逗号分隔/多参批量）检查当前用户是否还有可用订阅次数。
     */
    @GetMapping("/quota")
    @RateLimited(resource = "bff-member-subscribe-quota-query")
    @Operation(
            summary = "检查订阅消息可用次数",
            description = "BFF 由 JWT 登录态推导当前用户，不接受前端传 memberNo/openId/externalUserId；支持 templateId 或 templateIds。"
    )
    public ApiResponse<CrmMemberSubscribeQuotaView> queryQuota(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String templateId,
            @RequestParam(required = false) List<String> templateIds
    ) {
        List<String> normalizedTemplateIds = collectTemplateIds(templateId, templateIds);
        log.info("bff.member.subscribe-quota.query platform={} appId={} templateCount={}",
                user.platform(), user.appId(), normalizedTemplateIds.size());
        CrmMemberSubscribeQuotaQueryRequest request = new CrmMemberSubscribeQuotaQueryRequest(
                identity(user),
                normalizedTemplateIds
        );
        return memberResponse(
                () -> memberClient.querySubscribeQuota(request),
                "CRM_MEMBER_SUBSCRIBE_QUOTA_QUERY_FAILED",
                "订阅消息次数查询暂不可用"
        );
    }

    /**
     * 用户在小程序端订阅消息授权成功后，上报 templateId 使对应次数 +1。
     */
    @PostMapping("/quota/increment")
    @RateLimited(resource = "bff-member-subscribe-quota-increment")
    @Operation(
            summary = "上报订阅成功次数 +1",
            description = "BFF 由 JWT 登录态推导当前用户，不接受前端传 memberNo/openId/externalUserId；支持单个 templateId 或批量 templateIds。"
    )
    public ApiResponse<CrmMemberSubscribeQuotaView> incrementQuota(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody(required = false) SubscribeQuotaIncrementBody body
    ) {
        if (body == null) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED", "templateId 不能为空");
        }
        List<String> normalizedTemplateIds = collectTemplateIds(body.templateId(), body.templateIds());
        Integer delta = body.delta();
        log.info("bff.member.subscribe-quota.increment platform={} appId={} templateCount={} delta={}",
                user.platform(), user.appId(), normalizedTemplateIds.size(), delta);
        CrmMemberSubscribeQuotaIncrementRequest request = new CrmMemberSubscribeQuotaIncrementRequest(
                identity(user),
                normalizedTemplateIds,
                delta
        );
        return memberResponse(
                () -> memberClient.incrementSubscribeQuota(request),
                "CRM_MEMBER_SUBSCRIBE_QUOTA_INCREMENT_FAILED",
                "订阅消息次数上报暂不可用"
        );
    }

    private List<String> collectTemplateIds(String singleTemplateId, List<String> multiTemplateIds) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        appendSplit(result, singleTemplateId);
        if (multiTemplateIds != null) {
            for (String item : multiTemplateIds) {
                appendSplit(result, item);
            }
        }
        if (result.isEmpty()) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED", "templateId 不能为空");
        }
        if (result.size() > MAX_TEMPLATE_IDS) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_TOO_MANY", "单次最多处理 20 个 templateId");
        }
        return new ArrayList<>(result);
    }

    private void appendSplit(LinkedHashSet<String> target, String raw) {
        if (!StringUtils.hasText(raw)) {
            return;
        }
        for (String part : raw.split(",")) {
            if (StringUtils.hasText(part)) {
                target.add(part.trim());
            }
        }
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

    /**
     * 小程序上报订阅成功的请求体；支持传单个 templateId 或批量 templateIds，delta 默认为 1。
     */
    public record SubscribeQuotaIncrementBody(
            String templateId,
            List<String> templateIds,
            Integer delta
    ) {
    }
}
