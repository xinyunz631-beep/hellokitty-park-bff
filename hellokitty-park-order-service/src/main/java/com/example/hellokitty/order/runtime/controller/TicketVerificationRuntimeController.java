package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.order.runtime.verifier.TicketVerificationResponse;
import com.example.hellokitty.order.runtime.verifier.VerifyCouponRequest;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 商米设备快速通票码核销接口。
 */
@Tag(name = "票码核销", description = "商米设备核销快速通自产票码，并按设备号查询核销记录")
@RestController
@RequestMapping("/api/order/runtime/verifier/ticket-verifications")
public class TicketVerificationRuntimeController {

    private final TicketRuntimeService ticketRuntimeService;

    public TicketVerificationRuntimeController(TicketRuntimeService ticketRuntimeService) {
        this.ticketRuntimeService = ticketRuntimeService;
    }

    @PostMapping("/verify")
    @Operation(summary = "核销快速通票码", description = "扫描快速通二维码后由服务端核销本地票码实例，并同步订单与履约状态。")
    @RateLimited(resource = "order-runtime-ticket-verify")
    public ApiResponse<TicketVerificationResponse> verify(
            @Valid @RequestBody VerifyCouponRequest request
    ) {
        return ApiResponse.ok(ticketRuntimeService.verifyByDevice(request));
    }

    @GetMapping
    @Operation(
            summary = "查询设备核销记录",
            description = "分页查询指定设备号和单日的快速通票码核销记录，并返回结合退款终态计算的当前有效状态。"
    )
    public ApiResponse<List<TicketVerificationResponse>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @RequestParam(required = false) String deviceNo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate verificationDate
    ) {
        return ApiResponse.ok(ticketRuntimeService.deviceVerificationRecords(deviceNo, verificationDate, page, pageSize));
    }
}
