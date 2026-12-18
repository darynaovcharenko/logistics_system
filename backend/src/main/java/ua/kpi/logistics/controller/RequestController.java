package ua.kpi.logistics.controller;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.dto.Dto.*;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.ItemRepo;
import ua.kpi.logistics.repo.RequestRepo;
import ua.kpi.logistics.service.AuditService;
import ua.kpi.logistics.service.CurrentUser;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestRepo requests;
    private final ItemRepo items;
    private final CurrentUser currentUser;
    private final AuditService audit;

    public RequestController(RequestRepo requests, ItemRepo items, CurrentUser currentUser, AuditService audit) {
        this.requests = requests;
        this.items = items;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @PostMapping
    @Transactional
    public RequestDto create(@RequestBody RequestCreate req) {
        AppUser user = currentUser.get();
        if (user.getUnit() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Користувач не прив'язаний до підрозділу");
        }
        if (req.lines() == null || req.lines().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Додайте хоча б одну позицію");
        }
        SupplyRequest r = new SupplyRequest();
        r.setUnit(user.getUnit());
        r.setCreatedBy(user.getEmail());
        r.setStatus("NEW");
        r.setComment(req.comment());
        r.setCreatedAt(LocalDateTime.now());
        for (RequestLineIn in : req.lines()) {
            if (in.quantity() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Кількість має бути більшою за нуль");
            }
            RequestLine line = new RequestLine();
            line.setRequest(r);
            line.setItem(items.findById(in.itemId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Позицію не знайдено")));
            line.setQuantity(in.quantity());
            r.getLines().add(line);
        }
        requests.save(r);
        audit.log(user.getEmail(), "REQUEST_CREATE", "request " + r.getId());
        return toDto(r);
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<RequestDto> list() {
        AppUser user = currentUser.get();
        List<SupplyRequest> all = (user.getRole() == Role.USER && user.getUnit() != null)
                ? requests.findByUnitIdOrderByCreatedAtDesc(user.getUnit().getId())
                : requests.findAllByOrderByCreatedAtDesc();
        return all.stream().map(this::toDto).toList();
    }

    @PostMapping("/{id}/reject")
    @Transactional
    public RequestDto reject(@PathVariable Long id) {
        SupplyRequest r = requests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Запит не знайдено"));
        r.setStatus("REJECTED");
        requests.save(r);
        audit.log(currentUser.get().getEmail(), "REQUEST_REJECT", "request " + id);
        return toDto(r);
    }

    private RequestDto toDto(SupplyRequest r) {
        return new RequestDto(r.getId(), r.getUnit().getId(), r.getUnit().getName(), r.getStatus(), r.getCreatedBy(),
                String.valueOf(r.getCreatedAt()), r.getComment(),
                r.getLines().stream().map(l -> new RequestLineDto(l.getItem().getId(), l.getItem().getName(), l.getQuantity())).toList());
    }
}
