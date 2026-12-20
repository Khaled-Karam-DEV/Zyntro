package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanDto;
import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanRequest;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.payment.domain.InstallmentPlan;
import com.zyntro.api.payment.repository.InstallmentPlanRepository;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInstallmentPlanServiceTest {

    @Mock
    private InstallmentPlanRepository planRepository;
    @Mock
    private InstallmentCalculatorService calculatorService;
    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private AdminInstallmentPlanService service;

    @Test
    void createEvictsPlansCacheAndLogsAudit() {
        UUID planId = UUID.randomUUID();
        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(), Role.SUPER_ADMIN, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );
        AdminInstallmentPlanRequest req = new AdminInstallmentPlanRequest(
                "VALU_12M", "VALU", "valU", "فاليو", "BNPL",
                12, new BigDecimal("18.500"), new BigDecimal("2.00"), new BigDecimal("0.00"),
                new BigDecimal("1000.00"), new BigDecimal("200000.00"),
                true, true, 1
        );

        when(planRepository.existsByPlanCodeIgnoreCase("VALU_12M")).thenReturn(false);
        when(planRepository.save(any(InstallmentPlan.class))).thenAnswer(inv -> {
            InstallmentPlan p = inv.getArgument(0);
            p.setId(planId);
            return p;
        });

        AdminInstallmentPlanDto dto = service.create(req, principal);

        assertThat(dto.id()).isEqualTo(planId);
        assertThat(dto.planCode()).isEqualTo("VALU_12M");
        assertThat(dto.months()).isEqualTo(12);
        verify(calculatorService).evictPlansCache();
        verify(adminAuditService).record(
                eq(principal),
                eq("INSTALLMENT_PLAN_CREATE"),
                eq("INSTALLMENT_PLAN"),
                eq(planId.toString()),
                eq(null),
                any()
        );
    }

    @Test
    void setActiveEvictsCacheAndLogsUpdate() {
        UUID planId = UUID.randomUUID();
        InstallmentPlan existing = new InstallmentPlan();
        existing.setId(planId);
        existing.setPlanCode("CIB_6M");
        existing.setProviderCode("CIB");
        existing.setProviderNameEn("CIB Bank");
        existing.setProviderNameAr("بنك CIB");
        existing.setProviderType("BANK");
        existing.setTenureMonths(6);
        existing.setActive(true);

        when(planRepository.findById(planId)).thenReturn(Optional.of(existing));
        when(planRepository.save(any(InstallmentPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(), Role.SUPER_ADMIN, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );

        AdminInstallmentPlanDto updated = service.setActive(planId, false, principal);

        assertThat(updated.active()).isFalse();
        verify(calculatorService).evictPlansCache();
        verify(adminAuditService).record(
                eq(principal),
                eq("INSTALLMENT_PLAN_UPDATE"),
                eq("INSTALLMENT_PLAN"),
                eq(planId.toString()),
                any(),
                any()
        );
    }

    @Test
    void rejectsInvalidProviderType() {
        AdminInstallmentPlanRequest req = new AdminInstallmentPlanRequest(
                "BAD_12M", "BAD", "Bad", "سيء", "CRYPTO",
                12, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("500.00"), new BigDecimal("5000.00"),
                false, true, 1
        );
        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(), Role.SUPER_ADMIN, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );

        assertThatThrownBy(() -> service.create(req, principal))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo("INVALID_PROVIDER_TYPE"));
    }
}
