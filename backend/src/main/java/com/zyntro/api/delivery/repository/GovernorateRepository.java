package com.zyntro.api.delivery.repository;

import com.zyntro.api.delivery.domain.Governorate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GovernorateRepository extends JpaRepository<Governorate, UUID> {
    List<Governorate> findAllByActiveTrueOrderBySortOrderAscNameEnAsc();
}
