package com.example.hellokitty.member.service;

import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaIncrementRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaItemView;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaQueryRequest;
import com.example.hellokitty.common.crm.CrmMemberSubscribeQuotaView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.member.mapper.MemberSubscribeQuotaMapper;
import com.example.hellokitty.member.mapper.MemberSubscribeQuotaMapper.QuotaRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 会员小程序订阅消息模板次数查询与累加服务。
 */
@Service
public class MemberSubscribeQuotaService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final int MAX_TEMPLATE_IDS = 20;
    private static final int MAX_TEMPLATE_ID_LENGTH = 128;
    private static final int MAX_DELTA = 10;

    private final MemberSubscribeQuotaMapper mapper;

    public MemberSubscribeQuotaService(MemberSubscribeQuotaMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 按当前用户身份与模板列表查询订阅消息剩余次数。
     */
    public CrmMemberSubscribeQuotaView queryQuota(CrmMemberSubscribeQuotaQueryRequest request) {
        if (request == null) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_REQUEST_INVALID", "订阅次数查询请求不能为空");
        }
        CrmMemberIdentity identity = validateIdentity(request.identity());
        List<String> templateIds = normalizeTemplateIds(request.templateIds());
        return buildView(identity, templateIds);
    }

    /**
     * 用户在小程序端同意订阅后，按模板累加可用次数（默认 +1）。
     */
    @Transactional
    public CrmMemberSubscribeQuotaView incrementQuota(CrmMemberSubscribeQuotaIncrementRequest request) {
        if (request == null) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_REQUEST_INVALID", "订阅次数上报请求不能为空");
        }
        CrmMemberIdentity identity = validateIdentity(request.identity());
        List<String> templateIds = normalizeTemplateIds(request.templateIds());
        int delta = resolveDelta(request.delta());
        OffsetDateTime now = OffsetDateTime.now(SHANGHAI);
        for (String templateId : templateIds) {
            mapper.incrementQuota(
                    identity.platform(),
                    identity.appId(),
                    identity.externalUserId(),
                    templateId,
                    delta,
                    now
            );
        }
        return buildView(identity, templateIds);
    }

    private CrmMemberSubscribeQuotaView buildView(CrmMemberIdentity identity, List<String> templateIds) {
        List<QuotaRow> rows = mapper.findByIdentityAndTemplates(
                identity.platform(),
                identity.appId(),
                identity.externalUserId(),
                templateIds
        );
        Map<String, QuotaRow> byTemplateId = new LinkedHashMap<>();
        if (rows != null) {
            for (QuotaRow row : rows) {
                if (row != null && StringUtils.hasText(row.templateId())) {
                    byTemplateId.put(row.templateId(), row);
                }
            }
        }
        List<CrmMemberSubscribeQuotaItemView> items = new ArrayList<>(templateIds.size());
        boolean allHaveQuota = true;
        int minRemaining = Integer.MAX_VALUE;
        for (String templateId : templateIds) {
            QuotaRow row = byTemplateId.get(templateId);
            int remaining = row == null ? 0 : Math.max(0, row.remainingCount());
            int granted = row == null ? 0 : Math.max(0, row.totalGrantedCount());
            int consumed = row == null ? 0 : Math.max(0, row.totalConsumedCount());
            boolean hasQuota = remaining > 0;
            allHaveQuota = allHaveQuota && hasQuota;
            minRemaining = Math.min(minRemaining, remaining);
            items.add(new CrmMemberSubscribeQuotaItemView(
                    templateId,
                    hasQuota,
                    remaining,
                    granted,
                    consumed,
                    row == null ? null : row.lastSubscribedAt(),
                    row == null ? null : row.lastConsumedAt()
            ));
        }
        String singleTemplateId = templateIds.size() == 1 ? templateIds.get(0) : null;
        return new CrmMemberSubscribeQuotaView(
                singleTemplateId,
                allHaveQuota,
                minRemaining == Integer.MAX_VALUE ? 0 : minRemaining,
                items
        );
    }

    private CrmMemberIdentity validateIdentity(CrmMemberIdentity identity) {
        if (identity == null
                || !StringUtils.hasText(identity.platform())
                || !StringUtils.hasText(identity.appId())
                || !StringUtils.hasText(identity.externalUserId())) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_IDENTITY_REQUIRED", "当前用户小程序身份不完整");
        }
        return new CrmMemberIdentity(
                identity.platform().trim().toUpperCase(),
                identity.appId().trim(),
                identity.externalUserId().trim()
        );
    }

    private List<String> normalizeTemplateIds(List<String> rawTemplateIds) {
        if (rawTemplateIds == null || rawTemplateIds.isEmpty()) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED", "templateId 不能为空");
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String raw : rawTemplateIds) {
            if (!StringUtils.hasText(raw)) {
                continue;
            }
            String trimmed = raw.trim();
            if (trimmed.length() > MAX_TEMPLATE_ID_LENGTH) {
                throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_INVALID", "templateId 长度超出限制");
            }
            normalized.add(trimmed);
        }
        if (normalized.isEmpty()) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED", "templateId 不能为空");
        }
        if (normalized.size() > MAX_TEMPLATE_IDS) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_TOO_MANY", "单次最多处理 20 个 templateId");
        }
        return new ArrayList<>(normalized);
    }

    private int resolveDelta(Integer delta) {
        if (delta == null) {
            return 1;
        }
        if (delta < 1 || delta > MAX_DELTA) {
            throw new BizException("MEMBER_SUBSCRIBE_QUOTA_DELTA_INVALID", "delta 必须在 1 到 10 之间");
        }
        return delta;
    }
}
