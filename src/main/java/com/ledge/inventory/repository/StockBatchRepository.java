package com.ledge.inventory.repository;

import com.ledge.inventory.domain.StockBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {
    List<StockBatch> findByCompanyIdAndProductIdAndWarehouseIdAndQtyRemainingGreaterThanOrderByCreatedAtAscIdAsc(
            Long companyId, Long productId, Long warehouseId, BigDecimal minRemaining
    );
    List<StockBatch> findByCompanyIdAndQtyRemainingGreaterThanOrderByExpiryDateAsc(
            Long companyId, BigDecimal minRemaining
    );
}
