package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Item;

public interface ItemRepo extends JpaRepository<Item, Long> {
}
