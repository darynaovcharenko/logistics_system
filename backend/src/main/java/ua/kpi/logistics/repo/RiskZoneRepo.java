package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.RiskZone;

public interface RiskZoneRepo extends JpaRepository<RiskZone, Long> {
}
