package ua.kpi.logistics.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class ReportRules {

    private ReportRules() {
    }

    public static String normalizeText(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("\\s+", " ").trim();
    }

    public static List<String> checkDate(String date, LocalDate today) {
        List<String> errors = new ArrayList<>();
        try {
            LocalDate d = LocalDate.parse(date);
            if (d.isAfter(today)) errors.add("Дата звіту в майбутньому: " + d);
        } catch (Exception e) {
            errors.add("Некоректна або відсутня дата звіту: «" + date + "»");
        }
        return errors;
    }

    public static List<String> checkItem(String name, ReportData.ReportItem it, String normRawText, boolean checkEvidence) {
        List<String> errors = new ArrayList<>();
        if (it.closing == null) {
            errors.add(name + ": не вказано залишок");
            return errors;
        }
        if (it.closing < 0 || (it.received != null && it.received < 0) || (it.consumed != null && it.consumed < 0)) {
            errors.add(name + ": значення не можуть бути від'ємними");
        }
        if (it.closing > 1_000_000) {
            errors.add(name + ": підозріло велике значення залишку");
        }
        if (it.opening != null && it.received != null && it.consumed != null) {
            double expected = it.opening + it.received - it.consumed;
            if (Math.abs(expected - it.closing) > 0.001) {
                errors.add(name + ": баланс не сходиться (" + it.opening + " + " + it.received
                        + " - " + it.consumed + " ≠ " + it.closing + ")");
            }
        } else if (it.received != null && it.consumed != null) {
            it.opening = it.closing - it.received + it.consumed;
            if (it.opening < 0) {
                errors.add(name + ": баланс не сходиться (залишок на початок вийшов від'ємним)");
            }
        }
        if (checkEvidence) {
            String ev = normalizeText(it.evidence);
            if (ev.isEmpty() || !normRawText.contains(ev)) {
                errors.add(name + ": цитату-доказ не знайдено в тексті звіту");
            }
        }
        return errors;
    }
}
