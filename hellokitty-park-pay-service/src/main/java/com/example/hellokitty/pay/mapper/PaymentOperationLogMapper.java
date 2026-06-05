package com.example.hellokitty.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.hellokitty.pay.domain.PaymentOperationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 支付操作明细留痕 MyBatis-Plus Mapper。
 */
@Mapper
public interface PaymentOperationLogMapper extends BaseMapper<PaymentOperationLog> {
}
