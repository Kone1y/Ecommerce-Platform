package com.ecommerce.order.controller;

import com.ecommerce.common.result.Result;
import com.ecommerce.order.dto.PaymentRequest;
import com.ecommerce.order.entity.PaymentRecord;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.security.SecurityUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public Result<PaymentRecord> createPayment(@AuthenticationPrincipal SecurityUserDetails userDetails,
                                               @Valid @RequestBody PaymentRequest request) {
        PaymentRecord record = paymentService.createPayment(
                userDetails.getUserId(), request.getOrderId(), request.getPaymentMethod()
        );
        return Result.success(record);
    }

    @PostMapping("/mock-callback")
    public Result<Void> mockCallback(@RequestBody Map<String, String> request) {
        String paymentNo = request.get("paymentNo");
        if (paymentNo == null || paymentNo.isEmpty()) {
            return Result.error(400, "paymentNo不能为空");
        }
        paymentService.mockPayCallback(paymentNo);
        return Result.success();
    }
}
