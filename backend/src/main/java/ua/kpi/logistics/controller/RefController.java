package ua.kpi.logistics.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.dto.Dto.*;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.*;
import ua.kpi.logistics.service.AuditService;
import ua.kpi.logistics.service.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RefController {

    private final UnitRepo units;
    private final CategoryRepo categories;
    private final ItemRepo items;
    private final DepotRepo depots;
    private final RiskZoneRepo zones;
    private final CurrentUser currentUser;
    private final AuditService audit;

    public RefController(UnitRepo units, CategoryRepo categories, ItemRepo items, DepotRepo depots,
                         RiskZoneRepo zones, CurrentUser currentUser, AuditService audit) {
        this.units = units;
        this.categories = categories;
        this.items = items;
        this.depots = depots;
        this.zones = zones;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    // підрозділи
    @GetMapping("/units")
    public List<UnitDto> units() {
        return units.findAll().stream().map(this::toDto).toList();
    }

    @PostMapping("/units")
    public UnitDto createUnit(@RequestBody UnitCreate req) {
        if (req.name() == null || req.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Вкажіть назву підрозділу");
        }
        MilitaryUnit u = new MilitaryUnit();
        u.setName(req.name().trim());
        u.setDirection(req.direction());
        u.setLat(req.lat());
        u.setLon(req.lon());
        u.setPersonnel(req.personnel());
        units.save(u);
        audit.log(currentUser.get().getEmail(), "UNIT_CREATE", u.getName());
        return toDto(u);
    }

    // підрозділи в радіусі від точки
    @GetMapping("/units/near")
    public List<UnitDto> near(@RequestParam double lat, @RequestParam double lon, @RequestParam double km) {
        return units.findNear(lat, lon, km * 1000).stream().map(this::toDto).toList();
    }

    // категорії
    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return categories.findAll().stream().map(c -> new CategoryDto(c.getId(), c.getName(), c.getCriticality())).toList();
    }

    @PostMapping("/categories")
    public CategoryDto createCategory(@RequestBody CategoryCreate req) {
        Category c = new Category();
        c.setName(req.name());
        c.setCriticality(Math.min(3, Math.max(1, req.criticality())));
        categories.save(c);
        audit.log(currentUser.get().getEmail(), "CATEGORY_CREATE", c.getName());
        return new CategoryDto(c.getId(), c.getName(), c.getCriticality());
    }

    // позиції МТЗ
    @GetMapping("/items")
    public List<ItemDto> items() {
        return items.findAll().stream().map(this::toDto).toList();
    }

    @PostMapping("/items")
    public ItemDto createItem(@RequestBody ItemCreate req) {
        Item it = new Item();
        it.setName(req.name());
        it.setUnitOfMeasure(req.unitOfMeasure());
        it.setAliases(req.aliases());
        it.setCategory(categories.findById(req.categoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Категорію не знайдено")));
        items.save(it);
        audit.log(currentUser.get().getEmail(), "ITEM_CREATE", it.getName());
        return toDto(it);
    }

    // склади й зони ризику
    @GetMapping("/depots")
    public List<DepotDto> depots() {
        return depots.findAll().stream()
                .map(d -> new DepotDto(d.getId(), d.getName(), d.getLat(), d.getLon(), d.getVehicles(), d.getCapacity())).toList();
    }

    @GetMapping("/risk-zones")
    public List<RiskZoneDto> riskZones() {
        return zones.findAll().stream().map(this::toDto).toList();
    }

    @PostMapping("/risk-zones")
    public RiskZoneDto createZone(@RequestBody RiskZoneCreate req) {
        RiskZone z = new RiskZone();
        z.setName(req.name());
        z.setLat(req.lat());
        z.setLon(req.lon());
        z.setRadiusKm(req.radiusKm());
        z.setWeight(req.weight());
        zones.save(z);
        audit.log(currentUser.get().getEmail(), "RISK_ZONE_CREATE", z.getName());
        return toDto(z);
    }

    @DeleteMapping("/risk-zones/{id}")
    public void deleteZone(@PathVariable Long id) {
        zones.deleteById(id);
        audit.log(currentUser.get().getEmail(), "RISK_ZONE_DELETE", String.valueOf(id));
    }

    private UnitDto toDto(MilitaryUnit u) {
        return new UnitDto(u.getId(), u.getName(), u.getDirection(), u.getLat(), u.getLon(), u.getPersonnel());
    }

    private ItemDto toDto(Item i) {
        return new ItemDto(i.getId(), i.getName(), i.getUnitOfMeasure(),
                i.getCategory() == null ? null : i.getCategory().getId(),
                i.getCategory() == null ? null : i.getCategory().getName());
    }

    private RiskZoneDto toDto(RiskZone z) {
        return new RiskZoneDto(z.getId(), z.getName(), z.getLat(), z.getLon(), z.getRadiusKm(), z.getWeight());
    }
}
