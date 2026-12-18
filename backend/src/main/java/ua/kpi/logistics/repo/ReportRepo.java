package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Report;

import java.util.List;
import java.util.Optional;

public interface ReportRepo extends JpaRepository<Report, Long> {
    Optional<Report> findBySha256(String sha256);

    List<Report> findAllByOrderByCreatedAtDesc();

    List<Report> findByUnitIdOrderByCreatedAtDesc(Long unitId);
}
