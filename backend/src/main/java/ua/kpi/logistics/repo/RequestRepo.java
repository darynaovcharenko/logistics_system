package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.SupplyRequest;

import java.util.List;

public interface RequestRepo extends JpaRepository<SupplyRequest, Long> {
    List<SupplyRequest> findAllByOrderByCreatedAtDesc();

    List<SupplyRequest> findByUnitIdOrderByCreatedAtDesc(Long unitId);
}
