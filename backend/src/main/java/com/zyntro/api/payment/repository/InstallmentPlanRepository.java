package com.zyntro.api.payment.repository;

import com.zyntro.api.payment.domain.InstallmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstallmentPlanRepository extends JpaRepository<InstallmentPlan, UUID> {

    List<InstallmentPlan> findByActiveTrueOrderBySortOrderAsc();

    List<InstallmentPlan> findAllByOrderBySortOrderAscTenureMonthsAsc();

    Optional<InstallmentPlan> findByPlanCodeIgnoreCaseAndActiveTrue(String planCode);

    boolean existsByPlanCodeIgnoreCase(String planCode);
}
