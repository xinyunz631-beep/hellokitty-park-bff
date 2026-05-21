package com.example.hellokitty.pay.provider;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.domain.PaymentChannel;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 根据支付渠道选择对应适配器。
 */
@Component
public class PaymentProviderRouter {

    private final Map<PaymentChannel, PaymentProvider> providers = new EnumMap<>(PaymentChannel.class);

    public PaymentProviderRouter(List<PaymentProvider> providers) {
        providers.forEach(provider -> this.providers.put(provider.channel(), provider));
    }

    /**
     * 获取指定渠道的支付适配器。
     */
    public PaymentProvider get(PaymentChannel channel) {
        PaymentProvider provider = providers.get(channel);
        if (provider == null) {
            throw new BizException("PAY_CHANNEL_UNSUPPORTED", "暂不支持该支付渠道");
        }
        return provider;
    }
}
