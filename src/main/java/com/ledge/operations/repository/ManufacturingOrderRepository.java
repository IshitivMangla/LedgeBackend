package com.ledge.operations.repository;

import com.ledge.operations.domain.ManufacturingOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ManufacturingOrderRepository extends JpaRepository<ManufacturingOrder, Long> {
    List<ManufacturingOrder> findByCompanyIdOrderByOrderDateDescIdDesc(Long companyId);
}
