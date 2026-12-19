package com.zyntro.api.payment.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.payment.dto.PaymentDtos.SandboxCompleteRequest;
import com.zyntro.api.payment.dto.PaymentDtos.SandboxCompleteResponseDto;
import com.zyntro.api.payment.dto.PaymentDtos.SandboxSessionDetailDto;
import com.zyntro.api.payment.dto.PaymentDtos.WebhookAckDto;
import com.zyntro.api.payment.service.PaymentSessionService;
import com.zyntro.api.payment.service.PaymentWebhookService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentSessionService paymentSessionService;
    private final PaymentWebhookService paymentWebhookService;

    @GetMapping("/sandbox/sessions/{sessionId}")
    public ApiResponse<SandboxSessionDetailDto> getSandboxSession(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String sessionId,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(paymentSessionService.getSandboxSession(principal.userId(), sessionId));
    }

    @PostMapping("/sandbox/sessions/{sessionId}/complete")
    public ApiResponse<SandboxCompleteResponseDto> completeSandboxSession(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String sessionId,
            @Valid @RequestBody SandboxCompleteRequest request,
            HttpServletRequest httpRequest
    ) {
        boolean success = "SUCCESS".equalsIgnoreCase(request.outcome());
        return ApiResponse.ok(paymentSessionService.completeSandboxSession(
                principal.userId(),
                sessionId,
                success,
                request.failureReason(),
                extractClientIp(httpRequest)
        ));
    }

    @PostMapping("/webhooks/{provider}")
    public ApiResponse<WebhookAckDto> handleWebhook(
            @PathVariable String provider,
            @RequestBody(required = false) String rawBody,
            @RequestHeader Map<String, String> headers,
            @RequestParam Map<String, String> queryParams,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.ok(paymentWebhookService.processWebhook(
                provider,
                rawBody == null ? "" : rawBody,
                headers,
                queryParams,
                extractClientIp(httpRequest)
        ));
    }

    private static String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
