package com.example.hellokitty.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.hellokitty.pay.domain.PaymentRefundRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 支付退款流水 Mapper。
 */
@Mapper
public interface PaymentRefundMapper extends BaseMapper<PaymentRefundRecord> {
}
