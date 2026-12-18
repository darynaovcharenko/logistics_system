package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.*;
import ua.kpi.logistics.dto.Dto.PlanRequest;
import ua.kpi.logistics.dto.Dto.PlanResponse;
import ua.kpi.logistics.service.RoutingService;

@RestController
@RequestMapping("/api/routes")
public class RouteController {

    private final RoutingService service;

    public RouteController(RoutingService service) {
        this.service = service;
    }

    @PostMapping("/plan")
    public PlanResponse plan(@RequestBody PlanRequest req) {
        return service.plan(req);
    }
}
