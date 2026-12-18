package ua.kpi.logistics.dto;

import java.util.List;
import java.util.Map;

public class Dto {

    // автентифікація і користувачі
    public record LoginRequest(String email, String password) {}
    public record LoginResponse(String token, String role, String fullName, Long unitId) {}
    public record UserDto(Long id, String email, String fullName, String role, Long unitId, String unitName) {}
    public record UserCreate(String email, String fullName, String password, String role, Long unitId) {}

    // довідники
    public record UnitDto(Long id, String name, String direction, double lat, double lon, int personnel) {}
    public record UnitCreate(String name, String direction, double lat, double lon, int personnel) {}
    public record CategoryDto(Long id, String name, int criticality) {}
    public record CategoryCreate(String name, int criticality) {}
    public record ItemDto(Long id, String name, String unitOfMeasure, Long categoryId, String categoryName) {}
    public record ItemCreate(String name, String unitOfMeasure, String aliases, Long categoryId) {}
    public record DepotDto(Long id, String name, double lat, double lon, int vehicles, int capacity) {}
    public record RiskZoneDto(Long id, String name, double lat, double lon, double radiusKm, double weight) {}
    public record RiskZoneCreate(String name, double lat, double lon, double radiusKm, double weight) {}

    // залишки
    public record StockDto(Long unitId, String unitName, Long itemId, String itemName, String uom,
                           double quantity, String updatedAt) {}

    // звіти
    public record ReportDto(Long id, String filename, String status, String method, Double confidence,
                            String unitName, String uploadedBy, String createdAt, String errors) {}
    public record ReportDetailDto(ReportDto info, String rawText, String structuredJson) {}
    public record FixRequest(String structuredJson) {}

    // запити на МТЗ
    public record RequestLineIn(Long itemId, double quantity) {}
    public record RequestCreate(String comment, List<RequestLineIn> lines) {}
    public record RequestLineDto(Long itemId, String itemName, double quantity) {}
    public record RequestDto(Long id, Long unitId, String unitName, String status, String createdBy,
                             String createdAt, String comment, List<RequestLineDto> lines) {}

    // доставки та маршрути
    public record StopDto(int seqNo, Long unitId, String unitName, double lat, double lon,
                          List<RequestLineDto> lines) {}
    public record DeliveryDto(Long id, Long depotId, String depotName, double depotLat, double depotLon,
                              String status, double distanceKm, String solver, double deliveredShare,
                              String createdAt, List<StopDto> stops) {}
    public record StatusChange(String status, Double share) {}
    public record PlanRequest(Integer leadTimeDays, Double minProbability) {}
    public record PlanResponse(String solver, List<DeliveryDto> deliveries, List<String> droppedUnits, String message) {}

    // аналітика
    public record DeficitRow(Long unitId, String unitName, String direction, Long itemId, String itemName, String uom,
                             double stock, double dos, double pDef, double priority,
                             List<Double> p10, List<Double> p50, List<Double> p90,
                             double needQty, boolean anomaly) {}
    public record DeficitResponse(Map<String, Object> metrics, List<DeficitRow> rows, String lastDay) {}
    public record HistoryPoint(String day, double qty) {}

    // аудит
    public record AuditDto(Long id, String who, String action, String details, String createdAt) {}
}
