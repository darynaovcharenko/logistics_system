package ua.kpi.logistics.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportRulesTest {

    private static final List<String> UNITS = List.of("Частина №16", "Частина №3");
    private static final List<ReportValidator.RefItem> ITEMS = List.of(
            new ReportValidator.RefItem("Турнікет", "шт", "турнікети,турнікет cat"),
            new ReportValidator.RefItem("Паливо дизельне", "л", "дизпаливо,дизель,дп"));
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private ReportData report(String unit, String date, String item, Double opening, Double received, Double consumed, Double closing) {
        ReportData d = new ReportData();
        d.unit = unit;
        d.reportDate = date;
        ReportData.ReportItem it = new ReportData.ReportItem();
        it.item = item;
        it.opening = opening;
        it.received = received;
        it.consumed = consumed;
        it.closing = closing;
        d.items.add(it);
        return d;
    }

    @Test
    void correctReportIsAccepted() {
        ReportData d = report("частина 16", "2026-11-19", "турнікети", 20.0, 10.0, 8.0, 22.0);
        assertTrue(ReportValidator.validate(d, "", false, UNITS, ITEMS, TODAY).isEmpty());
        assertEquals("Частина №16", d.unit);            
        assertEquals("Турнікет", d.items.get(0).item);
    }

    @Test
    void balanceMismatchIsRejected() {
        ReportData d = report("Частина №16", "2026-11-19", "Турнікет", 20.0, 10.0, 8.0, 30.0);
        assertFalse(ReportValidator.validate(d, "", false, UNITS, ITEMS, TODAY).isEmpty());
    }

    @Test
    void futureDateAndUnknownUnitAreRejected() {
        assertFalse(ReportValidator.validate(report("Частина №16", "2026-12-31", "Турнікет", null, null, null, 5.0), "", false, UNITS, ITEMS, TODAY).isEmpty());
        assertFalse(ReportValidator.validate(report("Частина №99", "2026-11-19", "Турнікет", null, null, null, 5.0), "", false, UNITS, ITEMS, TODAY).isEmpty());
    }

    @Test
    void evidenceMustBePresentInText() {
        ReportData d = report("Частина №16", "2026-11-19", "Турнікет", null, null, null, 22.0);
        d.items.get(0).evidence = "Турнікет: залишок 22 шт";
        assertTrue(ReportValidator.validate(d, "Частина №16. Турнікет: залишок 22 шт", true, UNITS, ITEMS, TODAY).isEmpty());
        assertFalse(ReportValidator.validate(d, "Частина №16. Інший текст", true, UNITS, ITEMS, TODAY).isEmpty());
    }

    @Test
    void similarityHandlesTypos() {
        assertTrue(TextSimilarity.similarity("Турнікети", "Турнікет") >= 0.75);
        assertTrue(TextSimilarity.similarity("Паливо диз.", "Паливо дизельне") >= 0.5);
        assertTrue(TextSimilarity.similarity("турнікет", "бинт") < 0.5);        
        assertEquals(1.0, TextSimilarity.similarity("Частина № 16", "частина №16"), 1e-9);
    }
}
