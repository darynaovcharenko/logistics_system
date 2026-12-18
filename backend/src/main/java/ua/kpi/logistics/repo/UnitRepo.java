package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.kpi.logistics.entity.MilitaryUnit;

import java.util.List;

public interface UnitRepo extends JpaRepository<MilitaryUnit, Long> {

    // підрозділи в радіусі від точки
    @Query(value = "SELECT * FROM military_unit u WHERE ST_DWithin(u.geom, "
            + "CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography), :meters)", nativeQuery = true)
    List<MilitaryUnit> findNear(@Param("lat") double lat, @Param("lon") double lon, @Param("meters") double meters);
}
