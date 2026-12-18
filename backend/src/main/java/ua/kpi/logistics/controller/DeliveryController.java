package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.*;
import ua.kpi.logistics.dto.Dto.DeliveryDto;
import ua.kpi.logistics.dto.Dto.StatusChange;
import ua.kpi.logistics.service.DeliveryService;

import java.util.List;

@RestController
@RequestMapping("/api/deliveries")
public class DeliveryController {

    private final DeliveryService service;

    public DeliveryController(DeliveryService service) {
        this.service = service;
    }

    @GetMapping
    public List<DeliveryDto> list() {
        return service.list();
    }

    @PostMapping("/{id}/status")
    public DeliveryDto status(@PathVariable Long id, @RequestBody StatusChange req) {
        return service.changeStatus(id, req.status(), req.share());
    }
}
