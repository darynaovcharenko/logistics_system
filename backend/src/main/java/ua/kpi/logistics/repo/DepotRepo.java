package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Depot;

public interface DepotRepo extends JpaRepository<Depot, Long> {
}
