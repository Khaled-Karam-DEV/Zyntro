package com.zyntro.api.payment.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.payment.dto.PaymentDtos.InstallmentCalculationResponseDto;
import com.zyntro.api.payment.dto.PaymentDtos.ProductSellerOffersResponseDto;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import com.zyntro.api.payment.service.SellerOfferService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class InstallmentController {

    private final InstallmentCalculatorService installmentCalculatorService;
    private final SellerOfferService sellerOfferService;

    @GetMapping("/products/{slug}/installments")
    public ApiResponse<InstallmentCalculationResponseDto> getProductInstallments(
            @PathVariable String slug,
            @RequestParam(required = false) String sku,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(installmentCalculatorService.calculateForProduct(slug, sku, locale));
    }

    @GetMapping("/payments/installments/calculate")
    public ApiResponse<InstallmentCalculationResponseDto> calculateInstallments(
            @RequestParam BigDecimal amount,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(installmentCalculatorService.calculateForAmount(amount, locale));
    }

    @GetMapping("/products/{slug}/offers")
    public ApiResponse<ProductSellerOffersResponseDto> getProductSellerOffers(
            @PathVariable String slug,
            @RequestParam(required = false) String sku,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(sellerOfferService.getOffersForProduct(slug, sku, locale));
    }
}
