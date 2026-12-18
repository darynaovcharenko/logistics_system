package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.IntensityIndex;

import java.time.LocalDate;
import java.util.List;

public interface IntensityRepo extends JpaRepository<IntensityIndex, Long> {
    List<IntensityIndex> findByDayGreaterThanEqual(LocalDate from);
}
