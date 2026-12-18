package ua.kpi.logistics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.kpi.logistics.config.AiClient;
import ua.kpi.logistics.dto.Dto.DeficitResponse;
import ua.kpi.logistics.dto.Dto.DeficitRow;
import ua.kpi.logistics.dto.Dto.HistoryPoint;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.*;

import java.time.LocalDate;
import java.util.*;

@Service
public class AnalyticsService {

    private final UnitRepo units;
    private final StockRepo stocks;
    private final ConsumptionRepo consumptions;
    private final IntensityRepo intensities;
    private final AiClient ai;

    public AnalyticsService(UnitRepo units, StockRepo stocks, ConsumptionRepo consumptions,
                            IntensityRepo intensities, AiClient ai) {
        this.units = units;
        this.stocks = stocks;
        this.consumptions = consumptions;
        this.intensities = intensities;
        this.ai = ai;
    }

    private record Prepared(Map<String, Object> payload, Map<Long, MilitaryUnit> unitById, Map<String, Stock> stockByKey) {
    }

    private Prepared prepare(int leadTimeDays, double scenario) {
        LocalDate since = LocalDate.now().minusDays(120);

        // історія споживання
        Map<String, List<Map<String, Object>>> history = new HashMap<>();
        for (Consumption c : consumptions.findByDayGreaterThanEqual(since)) {
            String key = c.getUnit().getId() + "-" + c.getItem().getId();
            Map<String, Object> point = new HashMap<>();
            point.put("day", c.getDay().toString());
            point.put("qty", c.getQuantity());
            history.computeIfAbsent(key, k -> new ArrayList<>()).add(point);
        }

        
        List<Map<String, Object>> series = new ArrayList<>();
        Map<Long, MilitaryUnit> unitById = new HashMap<>();
        Map<String, Stock> stockByKey = new HashMap<>();
        for (MilitaryUnit u : units.findAll()) unitById.put(u.getId(), u);
        for (Stock s : stocks.findAll()) {
            String key = s.getUnit().getId() + "-" + s.getItem().getId();
            List<Map<String, Object>> h = history.get(key);
            if (h == null || h.isEmpty()) continue;       // без історії не прогнозуємо
            stockByKey.put(key, s);
            Map<String, Object> row = new HashMap<>();
            row.put("unit_id", s.getUnit().getId());
            row.put("item_id", s.getItem().getId());
            row.put("direction", s.getUnit().getDirection());
            row.put("personnel", s.getUnit().getPersonnel());
            row.put("criticality", s.getItem().getCategory() == null ? 2 : s.getItem().getCategory().getCriticality());
            row.put("stock", s.getQuantity());
            row.put("history", h);
            series.add(row);
        }

        // інтенсивність за напрямками
        List<Map<String, Object>> intensity = new ArrayList<>();
        for (IntensityIndex i : intensities.findByDayGreaterThanEqual(since)) {
            Map<String, Object> p = new HashMap<>();
            p.put("direction", i.getDirection());
            p.put("day", i.getDay().toString());
            p.put("value", i.getIdxValue());
            intensity.add(p);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("series", series);
        payload.put("intensity", intensity);
        payload.put("lead_time_days", leadTimeDays);
        payload.put("scenario", scenario);
        return new Prepared(payload, unitById, stockByKey);
    }

    @Transactional(readOnly = true)
    public DeficitResponse deficit(int leadTimeDays, double scenario) {
        Prepared prep = prepare(leadTimeDays, scenario);
        Map<Long, MilitaryUnit> unitById = prep.unitById();
        Map<String, Stock> stockByKey = prep.stockByKey();
        Map<String, Object> res = ai.forecast(prep.payload());

        // додаємо назви
        List<DeficitRow> rows = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) res.get("results");
        for (Map<String, Object> r : results) {
            long uid = num(r.get("unit_id")).longValue();
            long iid = num(r.get("item_id")).longValue();
            Stock s = stockByKey.get(uid + "-" + iid);
            if (s == null) continue;
            MilitaryUnit u = unitById.get(uid);
            rows.add(new DeficitRow(uid, u.getName(), u.getDirection(), iid, s.getItem().getName(),
                    s.getItem().getUnitOfMeasure(), s.getQuantity(),
                    num(r.get("dos")).doubleValue(), num(r.get("p_def")).doubleValue(),
                    num(r.get("priority")).doubleValue(),
                    list(r.get("p10")), list(r.get("p50")), list(r.get("p90")),
                    num(r.get("need_qty")).doubleValue(), Boolean.TRUE.equals(r.get("anomaly"))));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> metrics = (Map<String, Object>) res.get("metrics");
        return new DeficitResponse(metrics, rows, String.valueOf(res.get("last_day")));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> insights(int leadTimeDays, double scenario) {
        Prepared prep = prepare(leadTimeDays, scenario);
        // передаємо назви в ші сервіс
        Map<String, Object> unitNames = new HashMap<>();
        for (MilitaryUnit u : prep.unitById().values()) {
            unitNames.put(String.valueOf(u.getId()), Map.of("name", u.getName(), "direction", String.valueOf(u.getDirection())));
        }
        Map<String, Object> itemNames = new HashMap<>();
        for (Stock s : prep.stockByKey().values()) {
            itemNames.put(String.valueOf(s.getItem().getId()),
                    Map.of("name", s.getItem().getName(), "uom", s.getItem().getUnitOfMeasure()));
        }
        prep.payload().put("names", Map.of("units", unitNames, "items", itemNames));
        return ai.analyze(prep.payload());
    }

    @Transactional(readOnly = true)
    public List<HistoryPoint> history(Long unitId, Long itemId, int days) {
        LocalDate from = LocalDate.now().minusDays(days);
        return consumptions.findByUnitIdAndItemIdAndDayGreaterThanEqualOrderByDay(unitId, itemId, from).stream()
                .map(c -> new HistoryPoint(c.getDay().toString(), c.getQuantity())).toList();
    }

    private static Number num(Object o) {
        return o instanceof Number ? (Number) o : 0;
    }

    private static List<Double> list(Object o) {
        List<Double> out = new ArrayList<>();
        if (o instanceof List<?>) {
            for (Object x : (List<?>) o) out.add(num(x).doubleValue());
        }
        return out;
    }
}
