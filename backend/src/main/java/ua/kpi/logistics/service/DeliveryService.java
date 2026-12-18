package ua.kpi.logistics.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.dto.Dto.DeliveryDto;
import ua.kpi.logistics.dto.Dto.RequestLineDto;
import ua.kpi.logistics.dto.Dto.StopDto;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.DeliveryRepo;
import ua.kpi.logistics.repo.StockRepo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class DeliveryService {

    // з якого статусу в які можна перейти
    private static final Map<String, List<String>> ALLOWED = Map.of(
            "PROPOSED", List.of("CONFIRMED", "CANCELLED"),
            "CONFIRMED", List.of("IN_TRANSIT", "CANCELLED"),
            "IN_TRANSIT", List.of("DELIVERED", "PARTIAL"),
            "PARTIAL", List.of("DELIVERED"),
            "DELIVERED", List.of(),
            "CANCELLED", List.of());

    private final DeliveryRepo deliveries;
    private final StockRepo stocks;
    private final CurrentUser currentUser;
    private final AuditService audit;

    public DeliveryService(DeliveryRepo deliveries, StockRepo stocks, CurrentUser currentUser, AuditService audit) {
        this.deliveries = deliveries;
        this.stocks = stocks;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<DeliveryDto> list() {
        return deliveries.findAllByOrderByCreatedAtDesc().stream().map(this::toDto).toList();
    }

    @Transactional
    public DeliveryDto changeStatus(Long id, String newStatus, Double share) {
        AppUser user = currentUser.get();
        Delivery d = deliveries.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Доставку не знайдено"));

        if (!ALLOWED.getOrDefault(d.getStatus(), List.of()).contains(newStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Перехід " + d.getStatus() + " -> " + newStatus + " неможливий");
        }
        // підтверджує й скасовує планувальник
        boolean planning = newStatus.equals("CONFIRMED") || newStatus.equals("CANCELLED");
        if (planning && user.getRole() != Role.PLANNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Лише планувальник може підтверджувати або скасовувати");
        }
        if (!planning && user.getRole() != Role.LOGIST && user.getRole() != Role.PLANNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Немає прав");
        }

        // збільшення залишків згідно доставлених мтз
        if (newStatus.equals("DELIVERED")) {
            addToStock(d, 1.0 - d.getDeliveredShare());
            d.setDeliveredShare(1.0);
        } else if (newStatus.equals("PARTIAL")) {
            double s = share == null ? 0.5 : share;
            if (s <= 0 || s >= 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Частка для часткової доставки має бути між 0 і 1");
            }
            addToStock(d, s);
            d.setDeliveredShare(s);
        }
        d.setStatus(newStatus);
        deliveries.save(d);
        audit.log(user.getEmail(), "DELIVERY_STATUS", "delivery " + id + " -> " + newStatus);
        return toDto(d);
    }

    private void addToStock(Delivery d, double share) {
        for (DeliveryStop stop : d.getStops()) {
            for (DeliveryLine line : stop.getLines()) {
                Stock s = stocks.findByUnitIdAndItemId(stop.getUnit().getId(), line.getItem().getId()).orElseGet(() -> {
                    Stock n = new Stock();
                    n.setUnit(stop.getUnit());
                    n.setItem(line.getItem());
                    return n;
                });
                s.setQuantity(s.getQuantity() + line.getQuantity() * share);
                s.setUpdatedAt(LocalDateTime.now());
                stocks.save(s);
            }
        }
    }

    public DeliveryDto toDto(Delivery d) {
        List<StopDto> stops = d.getStops().stream().map(st -> new StopDto(
                st.getSeqNo(), st.getUnit().getId(), st.getUnit().getName(), st.getUnit().getLat(), st.getUnit().getLon(),
                st.getLines().stream().map(l -> new RequestLineDto(l.getItem().getId(), l.getItem().getName(), l.getQuantity())).toList()
        )).toList();
        return new DeliveryDto(d.getId(), d.getDepot().getId(), d.getDepot().getName(), d.getDepot().getLat(),
                d.getDepot().getLon(), d.getStatus(), d.getDistanceKm(), d.getSolver(), d.getDeliveredShare(),
                String.valueOf(d.getCreatedAt()), stops);
    }
}
