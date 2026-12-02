package com.ledge.inventory.repository;

import com.ledge.inventory.domain.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    interface ProductStockTotal {
        Long getProductId();
        BigDecimal getAvailableQuantity();
        BigDecimal getAvailableValue();
    }

    @Query("""
            SELECT m.productId AS productId,
                   COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.quantity ELSE -m.quantity END), 0) AS availableQuantity,
                   COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.totalCost ELSE -m.totalCost END), 0) AS availableValue
            FROM StockMovement m
            WHERE m.companyId = :companyId
              AND m.warehouseId IN (
                  SELECT w.id FROM Warehouse w WHERE w.companyId = :companyId AND w.active = true
              )
            GROUP BY m.productId
            """)
    List<ProductStockTotal> summarizeStockByProduct(Long companyId);

    List<StockMovement> findByCompanyIdAndProductIdOrderByMovementDateDescIdDesc(Long companyId, Long productId);
    List<StockMovement> findTop100ByCompanyIdOrderByMovementDateDescIdDesc(Long companyId);
    List<StockMovement> findByCompanyIdAndSourceModuleAndSourceId(Long companyId, String sourceModule, String sourceId);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.quantity ELSE -m.quantity END), 0)
            FROM StockMovement m
            WHERE m.companyId = :companyId AND m.productId = :productId AND m.warehouseId = :warehouseId
            """)
    BigDecimal getAvailableQty(Long companyId, Long productId, Long warehouseId);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.quantity ELSE -m.quantity END), 0)
            FROM StockMovement m
            WHERE m.companyId = :companyId AND m.productId = :productId
            """)
    BigDecimal getTotalAvailableQty(Long companyId, Long productId);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN m.direction = 'IN' THEN m.totalCost ELSE -m.totalCost END), 0)
            FROM StockMovement m
            WHERE m.companyId = :companyId AND m.productId = :productId AND m.warehouseId = :warehouseId
            """)
    BigDecimal getAvailableValue(Long companyId, Long productId, Long warehouseId);
}
