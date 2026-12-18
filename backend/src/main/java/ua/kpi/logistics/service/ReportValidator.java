package ua.kpi.logistics.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class ReportValidator {

    public record RefItem(String name, String uom, String aliases) {
    }

    private ReportValidator() {
    }

    public static List<String> validate(ReportData data, String rawText, boolean checkEvidence,
                                        List<String> unitNames, List<RefItem> refItems, LocalDate today) {
        List<String> errors = new ArrayList<>();

        // точний збіг
        String wanted = TextSimilarity.norm(data.unit);
        String found = null;
        for (String u : unitNames) {
            if (TextSimilarity.norm(u).equals(wanted)) found = u;
        }
        if (found == null) errors.add("Невідомий підрозділ: «" + data.unit + "»");
        else data.unit = found;

        errors.addAll(ReportRules.checkDate(data.reportDate, today));

        if (data.items == null || data.items.isEmpty()) {
            errors.add("У звіті не знайдено жодної позиції");
            return errors;
        }
        List<String> names = new ArrayList<>();
        List<String> aliases = new ArrayList<>();
        for (RefItem r : refItems) {
            names.add(r.name());
            aliases.add(r.aliases());
        }
        String normText = ReportRules.normalizeText(rawText);
        for (ReportData.ReportItem it : data.items) {
            int i = TextSimilarity.bestMatch(it.item, names, aliases, 0.75);
            if (i < 0) {
                errors.add("Невідома позиція: «" + it.item + "»");
                continue;
            }
            RefItem ref = refItems.get(i);
            it.item = ref.name();
            it.unitOfMeasure = ref.uom();
            errors.addAll(ReportRules.checkItem(ref.name(), it, normText, checkEvidence));
        }
        return errors;
    }
}
