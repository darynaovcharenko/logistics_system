package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.*;
import ua.kpi.logistics.config.AiClient;
import ua.kpi.logistics.dto.Dto.DeficitResponse;
import ua.kpi.logistics.dto.Dto.HistoryPoint;
import ua.kpi.logistics.service.AnalyticsService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService service;
    private final AiClient ai;

    public AnalyticsController(AnalyticsService service, AiClient ai) {
        this.service = service;
        this.ai = ai;
    }

    @GetMapping("/insights")
    public Map<String, Object> insights(@RequestParam(defaultValue = "2") int leadTime,
                                        @RequestParam(defaultValue = "1.0") double scenario) {
        return service.insights(leadTime, scenario);
    }

    @PostMapping("/ask")
    public Map<String, Object> ask(@RequestBody Map<String, Object> body) {
        return ai.ask(String.valueOf(body.get("question")), body.get("facts"));
    }

    @GetMapping("/deficit")
    public DeficitResponse deficit(@RequestParam(defaultValue = "2") int leadTime,
                                   @RequestParam(defaultValue = "1.0") double scenario) {
        return service.deficit(leadTime, scenario);
    }

    @GetMapping("/history")
    public List<HistoryPoint> history(@RequestParam Long unitId, @RequestParam Long itemId,
                                      @RequestParam(defaultValue = "30") int days) {
        return service.history(unitId, itemId, days);
    }
}
