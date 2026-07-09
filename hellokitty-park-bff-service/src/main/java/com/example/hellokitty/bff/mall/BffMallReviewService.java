package com.example.hellokitty.bff.mall;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.mall.BffMallReviewRecords.MallReviewItem;
import com.example.hellokitty.bff.mall.BffMallReviewRecords.MallReviewsData;
import com.example.hellokitty.bff.mall.BffMallReviewRecords.MemberReviewLookupData;
import com.example.hellokitty.bff.mall.BffMallReviewRecords.MemberReviewLookupItem;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小程序商城评价读取服务。
 */
@Service
public class BffMallReviewService {

    private static final Logger log = LoggerFactory.getLogger(BffMallReviewService.class);

    private static final int REVIEW_LOOKUP_SIZE = 500;

    private final OrderClient orderClient;

    private final MemberClient memberClient;

    public BffMallReviewService(OrderClient orderClient, MemberClient memberClient) {
        this.orderClient = orderClient;
        this.memberClient = memberClient;
    }

    /**
     * 查询商品详情页可展示的商城评价。
     */
    public MallReviewsData reviews(String productId, int page, int size) {
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_REVIEW_PRODUCT_REQUIRED", "商品不能为空");
        }
        PageResult<Map<String, Object>> response = requireOk(
                orderClient.miniProgramOrderReviews(null, null, productId.trim(), "mall", "visible", page, size),
                "商城评价服务暂不可用"
        );
        List<MallReviewItem> items = response == null || response.list() == null
                ? List.of()
                : response.list().stream().map(this::toMallReview).toList();
        return new MallReviewsData(items, response == null ? 0 : response.total());
    }

    /**
     * 查询商品评价列表；订单“查看评价”场景可按当前会员查询自己的待审核评价。
     */
    public MallReviewsData reviews(
            AuthenticatedUser user,
            String productId,
            String orderNo,
            boolean includeMine,
            int page,
            int size
    ) {
        if (!includeMine) {
            return reviews(productId, page, size);
        }
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_REVIEW_PRODUCT_REQUIRED", "商品不能为空");
        }
        String memberNo = safeMemberNo(user);
        if (!StringUtils.hasText(memberNo)) {
            return new MallReviewsData(List.of(), 0);
        }
        PageResult<Map<String, Object>> response = requireOk(
                orderClient.miniProgramOrderReviews(memberNo, optionalText(orderNo), productId.trim(), "mall", null, page, size),
                "商城评价服务暂不可用"
        );
        List<MallReviewItem> items = response == null || response.list() == null
                ? List.of()
                : response.list().stream().map(this::toMallReview).toList();
        return new MallReviewsData(items, response == null ? 0 : response.total());
    }

    /**
     * 查询当前会员已提交的商城评价，用于订单待评价判断。
     */
    public MemberReviewLookupData mine(AuthenticatedUser user) {
        String memberNo = safeMemberNo(user);
        if (!StringUtils.hasText(memberNo)) {
            return new MemberReviewLookupData(List.of());
        }
        PageResult<Map<String, Object>> response = requireOk(
                orderClient.miniProgramOrderReviews(memberNo, null, null, "mall", null, 1, REVIEW_LOOKUP_SIZE),
                "商城评价服务暂不可用"
        );
        List<MemberReviewLookupItem> items = response == null || response.list() == null
                ? List.of()
                : response.list().stream().map(this::toLookupItem).toList();
        return new MemberReviewLookupData(items);
    }

    /**
     * 将后台评价快照映射成小程序商城详情展示结构。
     */
    private MallReviewItem toMallReview(Map<String, Object> source) {
        Map<String, Object> row = source == null ? Map.of() : new LinkedHashMap<>(source);
        boolean anonymous = boolValue(row.get("anonymous"));
        return new MallReviewItem(
                firstText(text(row.get("reviewId")), text(row.get("id"))),
                firstText(text(row.get("itemId"))),
                anonymous ? "匿名用户" : MallRuntimeSanitizer.sanitizeText(firstText(text(row.get("memberName")))),
                anonymous ? "" : MallRuntimeSanitizer.sanitizeUrl(firstText(text(row.get("avatarUrl")))),
                number(row.get("rating")),
                MallRuntimeSanitizer.sanitizeTextList(stringList(row.get("tags"))),
                MallRuntimeSanitizer.sanitizeText(firstText(text(row.get("content")))),
                sanitizeUrlList(stringList(row.get("imageUrls"))),
                anonymous,
                firstText(text(row.get("createdAt")), text(row.get("updatedAt")))
        );
    }

    /**
     * 将会员评价快照压缩成订单页待评价查重结构。
     */
    private MemberReviewLookupItem toLookupItem(Map<String, Object> source) {
        Map<String, Object> row = source == null ? Map.of() : new LinkedHashMap<>(source);
        return new MemberReviewLookupItem(
                firstText(text(row.get("orderNo"))),
                firstText(text(row.get("itemId"))),
                firstText(text(row.get("reviewId"))),
                firstText(text(row.get("reviewStatus")))
        );
    }

    /**
     * 尝试解析当前登录会员编号；资料服务短时不可用时不阻断订单页主链路。
     */
    private String safeMemberNo(AuthenticatedUser user) {
        try {
            CrmMemberProfileView profile = requireOk(memberClient.findProfile(identity(user)), "会员服务暂不可用");
            return profile == null ? "" : firstText(profile.memberNo());
        } catch (RuntimeException exception) {
            log.warn("bff.mall.review.member.degraded message={}", exception.getMessage());
            return "";
        }
    }

    /**
     * 构造 CRM 会员身份透传对象。
     */
    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(user.platform().name(), user.appId(), user.externalUserId());
    }

    /**
     * 校验上游响应成功，否则直接暴露真实失败原因。
     */
    private <T> T requireOk(ApiResponse<T> response, String fallbackMessage) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_MALL_REVIEW_SOURCE_UNAVAILABLE", response == null ? fallbackMessage : firstText(response.message(), fallbackMessage));
        }
        return response.data();
    }

    /**
     * 读取字符串列表字段，自动过滤空值。
     */
    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(this::text)
                .filter(StringUtils::hasText)
                .toList();
    }

    /**
     * 清洗评价图片地址列表。
     */
    private List<String> sanitizeUrlList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> sanitized = new java.util.ArrayList<>();
        for (String value : values) {
            String cleaned = MallRuntimeSanitizer.sanitizeUrl(value);
            if (StringUtils.hasText(cleaned)) {
                sanitized.add(cleaned);
            }
        }
        return List.copyOf(sanitized);
    }

    /**
     * 将任意值转成页面需要的布尔值。
     */
    private boolean boolValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return false;
        }
        String normalized = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized);
    }

    /**
     * 解析整数评分，缺失时保持为空，避免把脏数据伪装成五星好评。
     */
    private Integer number(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignore) {
                return null;
            }
        }
        return null;
    }

    /**
     * 将任意对象转为去空格字符串。
     */
    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /**
     * 选择第一个非空字符串，避免页面出现 null。
     */
    private String firstText(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String optionalText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
