package ua.kpi.logistics.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.config.AiClient;
import ua.kpi.logistics.dto.Dto.ReportDetailDto;
import ua.kpi.logistics.dto.Dto.ReportDto;
import ua.kpi.logistics.entity.*;
import ua.kpi.logistics.repo.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private final ReportRepo reports;
    private final UnitRepo units;
    private final ItemRepo items;
    private final StockRepo stocks;
    private final ConsumptionRepo consumptions;
    private final AiClient ai;
    private final NameMatcher matcher;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final ObjectMapper mapper = new ObjectMapper();

    public ReportService(ReportRepo reports, UnitRepo units, ItemRepo items, StockRepo stocks,
                         ConsumptionRepo consumptions, AiClient ai, NameMatcher matcher,
                         CurrentUser currentUser, AuditService audit) {
        this.reports = reports;
        this.units = units;
        this.items = items;
        this.stocks = stocks;
        this.consumptions = consumptions;
        this.ai = ai;
        this.matcher = matcher;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional
    public ReportDto upload(MultipartFile file) throws Exception {
        AppUser user = currentUser.get();
        byte[] bytes = file.getBytes();
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
    
        boolean binary = filename.endsWith(".xlsx") || filename.endsWith(".docx") || filename.endsWith(".pdf");
        String text = binary ? "" : new String(bytes, StandardCharsets.UTF_8);
        String hash = sha256(bytes);

        // дублікати
        if (reports.findBySha256(hash).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Такий файл уже завантажено");
        }

        Report r = new Report();
        r.setFilename(file.getOriginalFilename());
        r.setSha256(hash);
        r.setUploadedBy(user.getEmail());
        r.setRawText(text);
        r.setCreatedAt(LocalDateTime.now());
        r.setStatus("QUARANTINE");
        if (user.getRole() == Role.USER) r.setUnit(user.getUnit());   // користувач підрозділу бачить свої

        ReportData data;
        List<String> errors = new ArrayList<>();
        try {
            // розбір
            String kind = "";
            if (binary) {
                Map<String, Object> conv = ai.convert(r.getFilename(), bytes);
                text = String.valueOf(conv.get("text"));
                kind = String.valueOf(conv.get("kind"));
                r.setRawText(text);
            }
            if (filename.endsWith(".csv") || "csv".equals(kind)) {
                data = parseCsv(text);
                r.setMethod("csv");
                r.setConfidence(1.0);
            } else {
                Map<String, Object> res = ai.extract(text);
                data = mapper.convertValue(res, ReportData.class);
                r.setMethod(String.valueOf(res.get("method")));
                Object conf = res.get("confidence");
                r.setConfidence(conf instanceof Number ? ((Number) conf).doubleValue() : 0.0);
            }
        } catch (Exception e) {
            data = new ReportData();
            r.setMethod("error");
            r.setConfidence(0.0);
            errors.add("Не вдалося розібрати файл: " + e.getMessage());
        }

        // нормалізація і валідація
        errors.addAll(validate(data, text, "llm".equals(r.getMethod()), r, user));
        if (r.getConfidence() != null && "llm".equals(r.getMethod()) && r.getConfidence() < 0.6) {
            errors.add("Низька достовірність (" + r.getConfidence() + ") - потрібна ручна перевірка");
        }
        r.setStructuredJson(mapper.writeValueAsString(data));

        // запис у базу або карантин
        if (errors.isEmpty()) {
            apply(data, r.getUnit());
            r.setStatus("VALIDATED");
        } else {
            r.setErrors(String.join("\n", errors));
        }
        reports.save(r);
        audit.log(user.getEmail(), "REPORT_UPLOAD", r.getFilename() + " -> " + r.getStatus());
        return toDto(r);
    }

    @Transactional
    public ReportDto fix(Long id, String json) throws Exception {
        AppUser user = currentUser.get();
        Report r = find(id);
        if ("VALIDATED".equals(r.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Звіт уже прийнято");
        }
        ReportData data;
        try {
            data = mapper.readValue(json, ReportData.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некоректний JSON: " + e.getMessage());
        }
        // після виправлення цитати не перевіряємо
        List<String> errors = validate(data, r.getRawText(), false, r, user);
        r.setStructuredJson(mapper.writeValueAsString(data));
        if (r.getMethod() != null && !r.getMethod().endsWith("+manual")) {
            r.setMethod(r.getMethod() + "+manual");
        }
        if (errors.isEmpty()) {
            apply(data, r.getUnit());
            r.setStatus("VALIDATED");
            r.setErrors(null);
        } else {
            r.setErrors(String.join("\n", errors));
        }
        reports.save(r);
        audit.log(user.getEmail(), "REPORT_FIX", "report " + id + " -> " + r.getStatus());
        return toDto(r);
    }

    @Transactional
    public ReportDto reject(Long id) {
        Report r = find(id);
        if ("VALIDATED".equals(r.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Звіт уже прийнято");
        }
        r.setStatus("REJECTED");
        reports.save(r);
        audit.log(currentUser.get().getEmail(), "REPORT_REJECT", "report " + id);
        return toDto(r);
    }

    @Transactional(readOnly = true)
    public List<ReportDto> list() {
        AppUser user = currentUser.get();
        List<Report> all = (user.getRole() == Role.USER && user.getUnit() != null)
                ? reports.findByUnitIdOrderByCreatedAtDesc(user.getUnit().getId())
                : reports.findAllByOrderByCreatedAtDesc();
        return all.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ReportDetailDto get(Long id) {
        Report r = find(id);
        return new ReportDetailDto(toDto(r), r.getRawText(), r.getStructuredJson());
    }

    private List<String> validate(ReportData data, String rawText, boolean checkEvidence, Report r, AppUser user) {
        List<MilitaryUnit> allUnits = units.findAll();
        List<ReportValidator.RefItem> refs = items.findAll().stream()
                .map(i -> new ReportValidator.RefItem(i.getName(), i.getUnitOfMeasure(), i.getAliases())).toList();

        List<String> errors = new ArrayList<>(ReportValidator.validate(data, rawText, checkEvidence,
                allUnits.stream().map(MilitaryUnit::getName).toList(), refs, LocalDate.now()));

        // прив'язка до підрозділу
        MilitaryUnit unit = matcher.matchUnit(data.unit, allUnits);
        if (unit != null) {
            r.setUnit(unit);
            if (user.getRole() == Role.USER && user.getUnit() != null && !user.getUnit().getId().equals(unit.getId())) {
                errors.add("Звіт стосується іншого підрозділу (" + unit.getName() + ")");
            }
        }
        return errors;
    }

    private void apply(ReportData data, MilitaryUnit unit) {
        LocalDate day = LocalDate.parse(data.reportDate);
        List<Item> allItems = items.findAll();
        for (ReportData.ReportItem it : data.items) {
            Item item = matcher.matchItem(it.item, allItems);

            Stock s = stocks.findByUnitIdAndItemId(unit.getId(), item.getId()).orElseGet(() -> {
                Stock n = new Stock();
                n.setUnit(unit);
                n.setItem(item);
                return n;
            });
            s.setQuantity(it.closing);
            s.setUpdatedAt(LocalDateTime.now());
            stocks.save(s);

            if (it.consumed != null) {
                Consumption c = consumptions.findByUnitIdAndItemIdAndDay(unit.getId(), item.getId(), day)
                        .orElseGet(() -> {
                            Consumption n = new Consumption();
                            n.setUnit(unit);
                            n.setItem(item);
                            n.setDay(day);
                            return n;
                        });
                c.setQuantity(it.consumed);
                consumptions.save(c);
            }
        }
    }

    // unit,date,item,closing,received,consumed
    private ReportData parseCsv(String text) {
        ReportData data = new ReportData();
        String[] lines = text.split("\\r?\\n");
        if (lines.length < 2) throw new IllegalArgumentException("CSV порожній");
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) continue;
            String[] p = lines[i].split(",", -1);
            if (p.length < 4) throw new IllegalArgumentException("Рядок " + (i + 1) + ": замало колонок");
            if (data.unit == null) {
                data.unit = p[0].trim();
                data.reportDate = p[1].trim();
            } else if (!data.unit.equals(p[0].trim())) {
                throw new IllegalArgumentException("У файлі кілька підрозділів - завантажуйте окремо");
            }
            ReportData.ReportItem it = new ReportData.ReportItem();
            it.item = p[2].trim();
            it.closing = number(p[3]);
            it.received = p.length > 4 ? number(p[4]) : null;
            it.consumed = p.length > 5 ? number(p[5]) : null;
            data.items.add(it);
        }
        return data;
    }

    private Double number(String s) {
        if (s == null || s.isBlank()) return null;
        return Double.parseDouble(s.trim().replace(",", "."));
    }

    private String sha256(byte[] bytes) throws Exception {
        byte[] h = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : h) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private Report find(Long id) {
        Report r = reports.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Звіт не знайдено"));
        AppUser user = currentUser.get();
        if (user.getRole() == Role.USER && (r.getUnit() == null || user.getUnit() == null
                || !r.getUnit().getId().equals(user.getUnit().getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Немає доступу до цього звіту");
        }
        return r;
    }

    private ReportDto toDto(Report r) {
        return new ReportDto(r.getId(), r.getFilename(), r.getStatus(), r.getMethod(), r.getConfidence(),
                r.getUnit() == null ? null : r.getUnit().getName(), r.getUploadedBy(),
                String.valueOf(r.getCreatedAt()), r.getErrors());
    }
}
