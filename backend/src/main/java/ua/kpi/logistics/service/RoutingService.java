package ua.kpi.logistics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.logistics.config.AiClient;
import ua.kpi.logistics.dto.Dto.*;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RoutingService {

    private final AnalyticsService analytics;
    private final DepotRepo depots;
    private final RiskZoneRepo zones;
    private final UnitRepo units;
    private final ItemRepo items;
    private final DeliveryRepo deliveries;
    private final AiClient ai;
    private final DeliveryService deliveryService;
    private final CurrentUser currentUser;
    private final AuditService audit;

    public RoutingService(AnalyticsService analytics, DepotRepo depots, RiskZoneRepo zones, UnitRepo units,
                          ItemRepo items, DeliveryRepo deliveries, AiClient ai, DeliveryService deliveryService,
                          CurrentUser currentUser, AuditService audit) {
        this.analytics = analytics;
        this.depots = depots;
        this.zones = zones;
        this.units = units;
        this.items = items;
        this.deliveries = deliveries;
        this.ai = ai;
        this.deliveryService = deliveryService;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    // позиція майбутньої доставки
    private record Need(Long itemId, int qty) {}

    @Transactional
    public PlanResponse plan(PlanRequest req) {
        int lead = req.leadTimeDays() == null ? 2 : req.leadTimeDays();
        double minP = req.minProbability() == null ? 0.2 : req.minProbability();

        // критичні потреби
        DeficitResponse deficit = analytics.deficit(lead, 1.0);
        Map<Long, List<DeficitRow>> byUnit = deficit.rows().stream()
                .filter(r -> r.pDef() >= minP && r.needQty() > 0)
                .collect(Collectors.groupingBy(DeficitRow::unitId));
        if (byUnit.isEmpty()) {
            return new PlanResponse("none", List.of(), List.of(), "Критичних потреб не знайдено");
        }

        List<Depot> allDepots = depots.findAll();
        if (allDepots.isEmpty()) {
            return new PlanResponse("none", List.of(), List.of(), "У системі немає складів");
        }
        int maxCapacity = allDepots.stream().mapToInt(Depot::getCapacity).max().orElse(100);

        // вузли для оптимізатора
        Map<Long, List<Need>> needsByUnit = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (Map.Entry<Long, List<DeficitRow>> e : byUnit.entrySet()) {
            MilitaryUnit unit = units.findById(e.getKey()).orElseThrow();
            double total = e.getValue().stream().mapToDouble(DeficitRow::needQty).sum();
            double scale = total > maxCapacity ? maxCapacity / total : 1.0;   // не більше однієї машини
            List<Need> needs = new ArrayList<>();
            int demand = 0;
            for (DeficitRow r : e.getValue()) {
                int q = (int) Math.max(1, Math.floor(r.needQty() * scale));
                needs.add(new Need(r.itemId(), q));
                demand += q;
            }
            needsByUnit.put(unit.getId(), needs);
            double priority = e.getValue().stream().mapToDouble(DeficitRow::priority).max().orElse(0);
            Map<String, Object> node = new HashMap<>();
            node.put("unit_id", unit.getId());
            node.put("lat", unit.getLat());
            node.put("lon", unit.getLon());
            node.put("demand", demand);
            node.put("priority", priority);
            nodes.add(node);
        }

        List<Map<String, Object>> depotList = new ArrayList<>();
        for (Depot d : allDepots) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", d.getId());
            m.put("lat", d.getLat());
            m.put("lon", d.getLon());
            m.put("vehicles", d.getVehicles());
            m.put("capacity", d.getCapacity());
            depotList.add(m);
        }
        List<Map<String, Object>> zoneList = new ArrayList<>();
        for (RiskZone z : zones.findAll()) {
            Map<String, Object> m = new HashMap<>();
            m.put("lat", z.getLat());
            m.put("lon", z.getLon());
            m.put("radius_km", z.getRadiusKm());
            m.put("weight", z.getWeight());
            zoneList.add(m);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("depots", depotList);
        payload.put("nodes", nodes);
        payload.put("risk_zones", zoneList);

        // оптимізація маршрутів у ші сервісі
        Map<String, Object> res = ai.routes(payload);
        String solver = String.valueOf(res.get("solver"));

        List<DeliveryDto> created = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> routes = (List<Map<String, Object>>) res.get("routes");
        for (Map<String, Object> route : routes) {
            Depot depot = depots.findById(((Number) route.get("depot_id")).longValue()).orElseThrow();
            Delivery d = new Delivery();
            d.setDepot(depot);
            d.setStatus("PROPOSED");
            d.setSolver(solver);
            d.setDistanceKm(((Number) route.get("distance_km")).doubleValue());
            d.setCreatedAt(LocalDateTime.now());

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> stops = (List<Map<String, Object>>) route.get("stops");
            int seq = 1;
            for (Map<String, Object> st : stops) {
                long unitId = ((Number) st.get("unit_id")).longValue();
                DeliveryStop stop = new DeliveryStop();
                stop.setDelivery(d);
                stop.setSeqNo(seq++);
                stop.setUnit(units.findById(unitId).orElseThrow());
                for (Need n : needsByUnit.get(unitId)) {
                    DeliveryLine line = new DeliveryLine();
                    line.setStop(stop);
                    line.setItem(items.findById(n.itemId()).orElseThrow());
                    line.setQuantity(n.qty());
                    stop.getLines().add(line);
                }
                d.getStops().add(stop);
            }
            deliveries.save(d);
            created.add(deliveryService.toDto(d));
        }

        List<String> dropped = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Object> droppedIds = (List<Object>) res.get("dropped");
        if (droppedIds != null) {
            for (Object o : droppedIds) {
                units.findById(((Number) o).longValue()).ifPresent(u -> dropped.add(u.getName()));
            }
        }
        audit.log(currentUser.get().getEmail(), "ROUTES_PLAN",
                created.size() + " доставок, не охоплено підрозділів: " + dropped.size() + ", розв'язувач " + solver);
        return new PlanResponse(solver, created, dropped, "Побудовано маршрутів: " + created.size());
    }
}
