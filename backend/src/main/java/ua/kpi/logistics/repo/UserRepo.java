package ua.kpi.logistics.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ua.kpi.logistics.entity.AppUser;

import java.util.Optional;

public interface UserRepo extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
}
