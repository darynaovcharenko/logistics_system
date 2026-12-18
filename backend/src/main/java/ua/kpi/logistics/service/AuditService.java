package ua.kpi.logistics.service;

import org.springframework.stereotype.Service;
import ua.kpi.logistics.entity.AuditLog;
import ua.kpi.logistics.repo.AuditRepo;

import java.time.LocalDateTime;

@Service
public class AuditService {

    private final AuditRepo repo;

    public AuditService(AuditRepo repo) {
        this.repo = repo;
    }

    public void log(String who, String action, String details) {
        AuditLog a = new AuditLog();
        a.setWho(who);
        a.setAction(action);
        a.setDetails(details);
        a.setCreatedAt(LocalDateTime.now());
        repo.save(a);
    }
}
