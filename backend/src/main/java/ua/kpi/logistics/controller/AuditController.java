package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ua.kpi.logistics.dto.Dto.AuditDto;
import ua.kpi.logistics.repo.AuditRepo;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditRepo repo;

    public AuditController(AuditRepo repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<AuditDto> last() {
        return repo.findTop100ByOrderByCreatedAtDesc().stream()
                .map(a -> new AuditDto(a.getId(), a.getWho(), a.getAction(), a.getDetails(), String.valueOf(a.getCreatedAt())))
                .toList();
    }
}
