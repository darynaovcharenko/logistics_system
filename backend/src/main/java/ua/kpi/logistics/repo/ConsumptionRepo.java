package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Consumption;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ConsumptionRepo extends JpaRepository<Consumption, Long> {
    Optional<Consumption> findByUnitIdAndItemIdAndDay(Long unitId, Long itemId, LocalDate day);

    List<Consumption> findByDayGreaterThanEqual(LocalDate from);

    List<Consumption> findByUnitIdAndItemIdAndDayGreaterThanEqualOrderByDay(Long unitId, Long itemId, LocalDate from);
}
