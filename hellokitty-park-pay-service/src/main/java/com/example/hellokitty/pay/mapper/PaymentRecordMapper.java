package com.example.hellokitty.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.hellokitty.pay.domain.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 支付流水 MyBatis-Plus Mapper。
 */
@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {
}
