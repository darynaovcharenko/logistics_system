package ua.kpi.logistics.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ua.kpi.logistics.dto.Dto.FixRequest;
import ua.kpi.logistics.dto.Dto.ReportDetailDto;
import ua.kpi.logistics.dto.Dto.ReportDto;
import ua.kpi.logistics.service.ReportService;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @PostMapping("/upload")
    public ReportDto upload(@RequestParam("file") MultipartFile file) throws Exception {
        return service.upload(file);
    }

    @GetMapping
    public List<ReportDto> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public ReportDetailDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/{id}/fix")
    public ReportDto fix(@PathVariable Long id, @RequestBody FixRequest req) throws Exception {
        return service.fix(id, req.structuredJson());
    }

    @PostMapping("/{id}/reject")
    public ReportDto reject(@PathVariable Long id) {
        return service.reject(id);
    }
}
