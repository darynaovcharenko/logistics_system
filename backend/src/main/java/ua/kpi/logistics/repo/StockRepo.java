package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Stock;

import java.util.List;
import java.util.Optional;

public interface StockRepo extends JpaRepository<Stock, Long> {
    Optional<Stock> findByUnitIdAndItemId(Long unitId, Long itemId);

    List<Stock> findByUnitId(Long unitId);
}
