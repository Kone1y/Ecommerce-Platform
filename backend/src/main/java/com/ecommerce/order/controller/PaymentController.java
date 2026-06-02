package com.ecommerce.order.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.PaymentRequest;
import com.ecommerce.order.entity.PaymentRecord;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.security.SecurityUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
@Tag(name = "支付接口", description = "创建支付与模拟支付回调")
@SecurityRequirement(name = "Bearer")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @Operation(summary = "创建支付", description = "为指定订单创建支付记录")
    public Result<PaymentRecord> createPayment(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                               @Valid @RequestBody PaymentRequest request) {
        PaymentRecord record = paymentService.createPayment(
                userDetails.getUserId(), request.getOrderId(), request.getPaymentMethod()
        );
        return Result.success(record);
    }

    @PostMapping("/mock-callback")
    @Operation(summary = "模拟支付回调", description = "模拟第三方支付成功回调通知")
    public Result<Void> mockCallback(@RequestBody Map<String, String> request) {
        String paymentNo = request.get("paymentNo");
        if (paymentNo == null || paymentNo.isEmpty()) {
            return Result.error(400, "paymentNo不能为空");
        }
        paymentService.mockPayCallback(paymentNo);
        return Result.success();
    }
}
