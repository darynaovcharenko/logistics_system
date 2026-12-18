package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.Category;

public interface CategoryRepo extends JpaRepository<Category, Long> {
}
