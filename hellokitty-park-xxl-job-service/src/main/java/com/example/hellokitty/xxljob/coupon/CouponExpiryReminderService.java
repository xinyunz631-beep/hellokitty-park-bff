package com.example.hellokitty.xxljob.coupon;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.xxljob.mapper.CouponExpiryReminderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

/**
 * 为三天后到期的会员券准备微信订阅提醒 outbox 事件。
 */
@Service
public class CouponExpiryReminderService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final TypeReference<Map<String, Object>> PARAMETER_TYPE = new TypeReference<>() {
    };

    private final CouponExpiryReminderMapper mapper;
    private final ObjectMapper objectMapper;

    public CouponExpiryReminderService(CouponExpiryReminderMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    /** 每日任务扫描三天后到期的券；dry-run 参数只统计，不写 outbox。 */
    @Transactional
    public CouponExpiryReminderResult prepare(String jobParam) {
        JobParameters parameters = parseJobParameters(jobParam);
        LocalDate defaultTargetDate = LocalDate.now(SHANGHAI).plusDays(3);
        LocalDate targetDate = parameters.dryRun() && parameters.targetDate() != null
                ? parameters.targetDate()
                : defaultTargetDate;
        long candidateCount = mapper.countCandidates(targetDate);
        int queuedCount = parameters.dryRun() ? 0 : mapper.enqueueExpiryReminders(targetDate);
        return new CouponExpiryReminderResult(targetDate, candidateCount, queuedCount, parameters.dryRun());
    }

    private JobParameters parseJobParameters(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new JobParameters(false, null);
        }
        try {
            Map<String, Object> parameters = objectMapper.readValue(raw, PARAMETER_TYPE);
            boolean dryRun = Boolean.TRUE.equals(parameters.get("dryRun"));
            LocalDate targetDate = null;
            Object targetDateValue = parameters.get("targetDate");
            if (dryRun && targetDateValue != null && StringUtils.hasText(String.valueOf(targetDateValue))) {
                targetDate = LocalDate.parse(String.valueOf(targetDateValue));
            }
            return new JobParameters(dryRun, targetDate);
        } catch (Exception exception) {
            throw new BizException("XXL_COUPON_EXPIRY_JOB_PARAM_INVALID", "会员券到期提醒任务参数格式无效");
        }
    }

    private record JobParameters(boolean dryRun, LocalDate targetDate) {
    }
}
