package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.CreateOrderReviewRequest;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.CreateOrderReviewResponse;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.ReviewDraftData;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小程序订单评价服务。
 */
@Service
public class BffOrderReviewService {

    private static final Logger log = LoggerFactory.getLogger(BffOrderReviewService.class);

    private static final List<String> REVIEWABLE_ORDER_STATUSES = List.of(
            "FULFILLED",
            "COMPLETED",
            "USED",
            "PART_USED",
            "PARTIALLY_USED",
            "PARTIALLYUSED"
    );

    private final MemberClient memberClient;

    private final OrderClient orderClient;

    public BffOrderReviewService(OrderClient orderClient, MemberClient memberClient) {
        this.memberClient = memberClient;
        this.orderClient = orderClient;
    }

    /**
     * 读取当前订单可评价商品草稿。
     */
    public ReviewDraftData draft(AuthenticatedUser user, String orderNo, String itemId) {
        OrderView order = requireMallReviewableOrder(loadOrder(user, orderNo));
        OrderItemView item = resolveReviewItem(order, itemId);
        String resolvedItemId = firstText(item.itemId(), item.lineNo());
        Map<String, Object> submittedReview = findSubmittedReview(user, order.orderNo(), resolvedItemId);
        boolean alreadySubmitted = submittedReview != null;
        return new ReviewDraftData(
                order.orderNo(),
                resolvedItemId,
                resolvedItemId,
                firstText(item.itemName()),
                firstText(item.attributes() == null ? null : item.attributes().get("imageUrl"),
                        item.attributes() == null ? null : item.attributes().get("imageSrc"),
                        item.attributes() == null ? null : item.attributes().get("mainImageUrl")),
                alreadySubmitted,
                alreadySubmitted ? "该商品已提交评价，请勿重复提交" : "提交后将进入审核，审核通过后展示在商品详情页",
                alreadySubmitted ? firstText(text(submittedReview.get("reviewId"))) : null,
                alreadySubmitted ? firstText(text(submittedReview.get("reviewStatus"))) : null,
                alreadySubmitted ? numberValue(submittedReview.get("rating")) : null,
                alreadySubmitted ? stringListValue(submittedReview.get("tags")) : List.of(),
                alreadySubmitted ? firstText(text(submittedReview.get("content"))) : null,
                alreadySubmitted ? stringListValue(submittedReview.get("imageUrls")) : List.of(),
                alreadySubmitted ? boolValue(submittedReview.get("anonymous")) : null,
                alreadySubmitted ? firstText(text(submittedReview.get("createdAt"))) : null
        );
    }

    /**
     * 提交真实商城订单评价。
     */
    public CreateOrderReviewResponse create(AuthenticatedUser user, CreateOrderReviewRequest request) {
        String orderNo = request == null ? null : request.orderNo();
        OrderView order = requireMallReviewableOrder(loadOrder(user, orderNo));
        OrderItemView item = resolveReviewItem(order, request == null ? null : request.itemId());
        CrmMemberProfileView profile = requireMemberProfile(user);
        String memberNo = firstText(profile.memberNo());
        if (!StringUtils.hasText(memberNo)) {
            throw new BizException("BFF_ORDER_REVIEW_MEMBER_REQUIRED", "当前账号缺少会员资料，请先完成手机号授权");
        }
        if (hasSubmittedReview(user, order.orderNo(), item.itemId())) {
            throw new BizException("BFF_ORDER_REVIEW_ALREADY_EXISTS", "该商品已提交评价，请勿重复提交");
        }
        int rating = normalizeRating(request == null ? null : request.rating());
        String content = requireText(request == null ? null : request.content(), "BFF_ORDER_REVIEW_CONTENT_REQUIRED", "请填写评价内容");
        List<String> tags = stringList(request == null ? null : request.tags());
        List<String> imageUrls = stringList(request == null ? null : request.imageUrls());
        if (imageUrls.size() > 6) {
            throw new BizException("BFF_ORDER_REVIEW_IMAGE_LIMIT", "晒单图片最多上传 6 张");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderNo", order.orderNo());
        payload.put("itemId", firstText(item.itemId(), item.lineNo()));
        payload.put("businessType", "mall");
        payload.put("reviewStatus", "pendingReview");
        payload.put("memberNo", memberNo);
        payload.put("memberName", firstText(profile.nickName(), profile.memberNo()));
        payload.put("avatarUrl", firstText(profile.avatarUrl(), ""));
        payload.put("itemTitle", firstText(item.itemName(), item.itemId(), item.lineNo()));
        payload.put("rating", rating);
        payload.put("tags", tags);
        payload.put("content", content);
        payload.put("imageUrls", imageUrls);
        payload.put("anonymous", Boolean.TRUE.equals(request == null ? null : request.anonymous()));
        payload.put("operator", firstText(profile.nickName(), profile.memberNo(), "小程序提交"));
        Map<String, Object> response = requireOk(
                orderClient.createMiniProgramOrderReview(payload),
                "商城评价服务暂不可用",
                "BFF_ORDER_REVIEW_CREATE_FAILED"
        );
        return new CreateOrderReviewResponse(
                firstText(text(response.get("reviewId"))),
                firstText(text(response.get("reviewStatus")), "pendingReview"),
                "评价已提交，审核后展示"
        );
    }

    /**
     * 加载当前用户自己的订单详情，避免越权评价。
     */
    private OrderView loadOrder(AuthenticatedUser user, String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException("BFF_ORDER_REVIEW_ORDER_REQUIRED", "订单号不能为空");
        }
        MemberReviewScope scope = resolveMemberReviewScope(user);
        return MallRuntimeSanitizer.sanitizeMallOrder(
                requireOk(orderClient.detailForScope(
                                orderNo.trim(),
                                user.externalUserId(),
                                scope.memberNo(),
                                scope.phone(),
                                // 评价链路仅服务商城订单，年卡赠送身份证匹配不参与。
                                null,
                                true
                        ),
                        "订单服务暂不可用",
                        "BFF_ORDER_REVIEW_ORDER_UNAVAILABLE")
        );
    }

    private MemberReviewScope resolveMemberReviewScope(AuthenticatedUser user) {
        try {
            CrmMemberProfileView profile = requireMemberProfile(user);
            return new MemberReviewScope(firstText(profile.memberNo()), firstText(profile.phone()));
        } catch (RuntimeException exception) {
            log.warn("bff.order.review.member-scope.degraded externalUserId={} message={}",
                    user == null ? null : user.externalUserId(), exception.getMessage());
            return MemberReviewScope.nonMember();
        }
    }

    /**
     * 校验商城订单是否已经到达可评价状态。
     */
    private OrderView requireMallReviewableOrder(OrderView order) {
        if (order == null || !"MALL".equalsIgnoreCase(firstText(order.sceneType()))) {
            throw new BizException("BFF_ORDER_REVIEW_SCENE_INVALID", "当前订单不是商城订单");
        }
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if (!REVIEWABLE_ORDER_STATUSES.contains(status)) {
            throw new BizException("BFF_ORDER_REVIEW_STATUS_INVALID", "当前订单尚未完成，暂不可评价");
        }
        return order;
    }

    /**
     * 按商品编号定位待评价明细，未传时默认取首个商品。
     */
    private OrderItemView resolveReviewItem(OrderView order, String itemId) {
        List<OrderItemView> items = order == null || order.items() == null ? List.of() : order.items();
        if (items.isEmpty()) {
            throw new BizException("BFF_ORDER_REVIEW_ITEM_REQUIRED", "当前订单缺少可评价商品");
        }
        if (!StringUtils.hasText(itemId)) {
            return items.getFirst();
        }
        return items.stream()
                .filter(item -> item != null)
                .filter(item -> itemId.trim().equals(firstText(item.itemId(), item.lineNo())))
                .findFirst()
                .orElseThrow(() -> new BizException("BFF_ORDER_REVIEW_ITEM_NOT_FOUND", "当前订单未找到待评价商品"));
    }

    /**
     * 查询当前用户是否已经提交过该商品评价。
     */
    private boolean hasSubmittedReview(AuthenticatedUser user, String orderNo, String itemId) {
        return findSubmittedReview(user, orderNo, itemId) != null;
    }

    /**
     * 查询当前用户已提交的指定商品评价，供草稿页切换只读详情使用。
     */
    private Map<String, Object> findSubmittedReview(AuthenticatedUser user, String orderNo, String itemId) {
        String memberNo = safeMemberNo(user);
        if (!StringUtils.hasText(memberNo) || !StringUtils.hasText(orderNo) || !StringUtils.hasText(itemId)) {
            return null;
        }
        try {
            PageResult<Map<String, Object>> pageResult = requireOk(
                    orderClient.miniProgramOrderReviews(memberNo, orderNo, itemId, "mall", null, 1, 1),
                    "商城评价服务暂不可用",
                    "BFF_ORDER_REVIEW_QUERY_FAILED"
            );
            if (pageResult == null || pageResult.total() <= 0 || pageResult.list() == null || pageResult.list().isEmpty()) {
                return null;
            }
            return pageResult.list().getFirst();
        } catch (RuntimeException exception) {
            log.warn("bff.order.review.lookup.degraded orderNo={} itemId={} message={}", orderNo, itemId, exception.getMessage());
            return null;
        }
    }

    /**
     * 查询当前会员资料，提交评价时必须拿到真实会员编号。
     */
    private CrmMemberProfileView requireMemberProfile(AuthenticatedUser user) {
        return requireOk(memberClient.findProfile(identity(user)), "会员服务暂不可用", "BFF_ORDER_REVIEW_MEMBER_UNAVAILABLE");
    }

    /**
     * 尝试读取会员编号，草稿场景只做查重辅助，不强行阻断页面。
     */
    private String safeMemberNo(AuthenticatedUser user) {
        try {
            CrmMemberProfileView profile = requireMemberProfile(user);
            return profile == null ? "" : firstText(profile.memberNo());
        } catch (RuntimeException exception) {
            log.warn("bff.order.review.member.degraded message={}", exception.getMessage());
            return "";
        }
    }

    /**
     * 组装会员身份透传对象。
     */
    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(user.platform().name(), user.appId(), user.externalUserId());
    }

    /**
     * 校验上游接口成功返回。
     */
    private <T> T requireOk(ApiResponse<T> response, String fallbackMessage, String fallbackCode) {
        if (response == null || !response.success()) {
            throw new BizException(fallbackCode, response == null ? fallbackMessage : firstText(response.message(), fallbackMessage));
        }
        return response.data();
    }

    /**
     * 校验评分必填且范围合法，不允许后端再代用户补默认分数。
     */
    private int normalizeRating(Integer rating) {
        if (rating == null) {
            throw new BizException("BFF_ORDER_REVIEW_RATING_INVALID", "请选择评价分数");
        }
        int resolved = rating;
        if (resolved < 1 || resolved > 5) {
            throw new BizException("BFF_ORDER_REVIEW_RATING_INVALID", "评价分数必须在 1 到 5 之间");
        }
        return resolved;
    }

    /**
     * 校验文本必填项。
     */
    private String requireText(String value, String code, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(code, message);
        }
        return value.trim();
    }

    /**
     * 过滤空字符串列表，确保只提交真实图片地址和标签。
     */
    private List<String> stringList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    /**
     * 从上游 Map 响应安全读取字符串列表。
     */
    private List<String> stringListValue(Object value) {
        if (!(value instanceof List<?> values)) {
            return List.of();
        }
        return values.stream()
                .map(this::text)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    /**
     * 从上游 Map 响应读取整数。
     */
    private Integer numberValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (!StringUtils.hasText(text(value))) {
            return null;
        }
        try {
            return Integer.parseInt(text(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * 从上游 Map 响应读取布尔值。
     */
    private Boolean boolValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return null;
        }
        String normalized = text(value);
        if (!StringUtils.hasText(normalized)) {
            return null;
        }
        return "true".equalsIgnoreCase(normalized) || "1".equals(normalized) || "yes".equalsIgnoreCase(normalized);
    }

    /**
     * 将任意对象转成字符串。
     */
    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /**
     * 选择首个非空字符串。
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

    private record MemberReviewScope(String memberNo, String phone) {

        private static MemberReviewScope nonMember() {
            return new MemberReviewScope("", "");
        }
    }
}
