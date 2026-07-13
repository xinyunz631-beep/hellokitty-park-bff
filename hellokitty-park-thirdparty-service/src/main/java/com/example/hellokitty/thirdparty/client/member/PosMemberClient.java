package com.example.hellokitty.thirdparty.client.member;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveRequest;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * POS 兼容接口调用会员服务的内部客户端。
 */
@FeignClient(name = "hellokitty-park-member-service", path = "/api/member")
public interface PosMemberClient {

    /**
     * 反解小程序会员码，得到 POS 试算所需的会员身份。
     */
    @PostMapping("/crm/member-code/resolve")
    ApiResponse<CrmMemberCodeResolveView> resolveMemberCode(@RequestBody CrmMemberCodeResolveRequest request);

    /**
     * 查询会员 K 币余额，用于 POS 试算展示可用卡币额度。
     */
    @PostMapping("/crm/kcoin/balance")
    ApiResponse<Map<String, Object>> kcoinBalance(@RequestBody CrmMemberIdentity identity);

    /**
     * 按 POS 订单真实扣减会员 K 币，交易号用于幂等。
     */
    @PostMapping("/crm/kcoin/pos/debit")
    ApiResponse<CrmPosKcoinTransactionView> debitPosKcoin(
            @RequestBody CrmPosKcoinTransactionRequest request
    );

    /**
     * 按 POS 原订单净扣款上限返还会员 K 币，交易号用于幂等。
     */
    @PostMapping("/crm/kcoin/pos/refund")
    ApiResponse<CrmPosKcoinTransactionView> refundPosKcoin(
            @RequestBody CrmPosKcoinTransactionRequest request
    );
}
