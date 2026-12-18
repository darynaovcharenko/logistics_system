package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.*;
import ua.kpi.logistics.dto.Dto.StockDto;
import ua.kpi.logistics.entity.AppUser;
import ua.kpi.logistics.entity.Role;
import ua.kpi.logistics.entity.Stock;
import ua.kpi.logistics.repo.StockRepo;
import ua.kpi.logistics.service.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final StockRepo stocks;
    private final CurrentUser currentUser;

    public StockController(StockRepo stocks, CurrentUser currentUser) {
        this.stocks = stocks;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<StockDto> list(@RequestParam(required = false) Long unitId) {
        AppUser user = currentUser.get();
        List<Stock> rows;
        if (user.getRole() == Role.USER && user.getUnit() != null) {
            rows = stocks.findByUnitId(user.getUnit().getId());
        } else if (unitId != null) {
            rows = stocks.findByUnitId(unitId);
        } else {
            rows = stocks.findAll();
        }
        return rows.stream().map(s -> new StockDto(s.getUnit().getId(), s.getUnit().getName(), s.getItem().getId(),
                s.getItem().getName(), s.getItem().getUnitOfMeasure(), s.getQuantity(),
                String.valueOf(s.getUpdatedAt()))).toList();
    }
}
