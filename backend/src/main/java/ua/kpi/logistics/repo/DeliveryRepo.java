package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Delivery;

import java.util.List;

public interface DeliveryRepo extends JpaRepository<Delivery, Long> {
    List<Delivery> findAllByOrderByCreatedAtDesc();
}
