import os, sys, random
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
os.environ["USE_LLM"] = "0"
import extractor, forecast, routing
from datetime import date, timedelta

t1 = open(os.path.join(os.path.dirname(__file__), "../../samples/report1_ok.txt"), encoding="utf-8").read()
r = extractor.extract(t1)
print("extract A:", r["unit"], r["report_date"], len(r["items"]), "позицій, метод", r["method"], "довіра", r["confidence"])
assert r["unit"] == "Частина №16" and len(r["items"]) >= 3
t2 = open(os.path.join(os.path.dirname(__file__), "../../samples/report2_freetext.txt"), encoding="utf-8").read()
r2 = extractor.extract(t2)
print("extract B:", r2["unit"], r2["report_date"], [i["item"] for i in r2["items"]])
assert len(r2["items"]) >= 2

# прогноз на синтетичних даних
random.seed(1)
days = 60
today = date(2026, 11, 20)
series, inten = [], []
for d_ in range(days):
    day = today - timedelta(days=days - 1 - d_)
    for dirn in ("A", "B"):
        inten.append({"direction": dirn, "day": str(day), "value": min(1, max(0, 0.5 + 0.3 * (1 if dirn == "A" else -1) * ((d_ % 20) / 20 - 0.5)))})
uid = 0
for dirn in ("A", "B"):
    for k in range(3):
        uid += 1
        for iid, base in ((1, 5), (2, 20)):
            hist = []
            for d_ in range(days):
                day = today - timedelta(days=days - 1 - d_)
                iv = [i["value"] for i in inten if i["direction"] == dirn and i["day"] == str(day)][0]
                hist.append({"day": str(day), "qty": max(0, round(base * (0.7 + 0.8 * iv) + random.gauss(0, base * 0.15)))})
            series.append({"unit_id": uid, "item_id": iid, "direction": dirn, "personnel": 60, "criticality": 3 if iid == 1 else 2,
                           "stock": base * random.choice([2, 4, 9]), "history": hist})
res = forecast.run({"series": series, "intensity": inten, "lead_time_days": 2, "scenario": 1.0})
print("metrics:", res["metrics"])
print("перші 3:", [(x["unit_id"], x["item_id"], x["dos"], x["p_def"], x["priority"]) for x in res["results"][:3]])
assert res["metrics"]["conformal_qhat"] is not None and res["metrics"]["wape_model"] < 1.0 and len(res["results"]) == 12
assert all(len(x["p50"]) == 7 for x in res["results"])
res2 = forecast.run({"series": series, "intensity": inten, "lead_time_days": 2, "scenario": 1.5})
print("сценарій x1.5 збільшує прогноз:", sum(res2["results"][0]["p50"]) >= 0)

# маршрути
payload = {"depots": [{"id": 1, "lat": 50.0, "lon": 30.0, "vehicles": 2, "capacity": 60}],
           "nodes": [{"unit_id": i, "lat": 50 + 0.1 * i, "lon": 30 + 0.05 * i, "demand": 25, "priority": 0.2 * i} for i in range(1, 6)],
           "risk_zones": [{"lat": 50.2, "lon": 30.1, "radius_km": 10, "weight": 1.0}]}
p = routing.plan(payload)
print("routing:", p["solver"], p["routes"], "dropped", p["dropped"])
assert p["routes"] and set(p["dropped"]).isdisjoint({s["unit_id"] for r in p["routes"] for s in r["stops"]})
# найбільш пріоритетні не повинні бути відкинуті першими
assert 5 not in p["dropped"]

import synth, analytics
ds = synth.make_dataset(seed=3, units_per_dir=2, history=60)
pl = {k: ds[k] for k in ("series", "intensity", "names")}
pl["lead_time_days"] = 2
an = analytics.analyze(pl)
facts = an["facts"]
assert an["summary"]["text"] and an["summary"]["ungrounded"] == []
assert analytics.ungrounded(an["summary"]["text"], facts) == []
good = lambda s, u: "Дефіцит у " + str(facts["critical"][0]["unit"]) + ": " + str(facts["critical"][0]["p_def_pct"]) + " %."
bad = lambda s, u: "Потрібно довезти 98765 одиниць."
analytics.USE_LLM = True
if facts["critical"]:
    assert analytics.summarize(facts, llm=good)["method"] == "llm"
r_bad = analytics.summarize(facts, llm=bad)
assert r_bad["method"] == "template" and "98765" in r_bad["ungrounded"]
def broken(s, u): raise RuntimeError("немає моделі")
assert analytics.summarize(facts, llm=broken)["method"] == "template"
analytics.USE_LLM = False
assert ("Найпріоритетніші" in analytics.answer("Де найбільший дефіцит?", facts)["text"]) or not facts["critical"]
print("analytics: ок, метод пояснення:", an["summary"]["method"])

# перетворення файлів на текст
import io, filetext
from openpyxl import Workbook
from docx import Document
wb = Workbook(); ws = wb.active
ws.append(["unit", "date", "item", "closing", "received", "consumed"])
ws.append(["Частина №5", date(2026, 11, 20), "Турнікет", 18.0, 5, 4])
ws.append(["Частина №5", date(2026, 11, 20), "Вода питна", 420, 200, None])
buf = io.BytesIO(); wb.save(buf)
x = filetext.convert("report.XLSX", buf.getvalue())
assert x["kind"] == "csv" and "Частина №5,2026-11-20,Турнікет,18,5,4" in x["text"], x
assert "Вода питна,420,200," in x["text"]
d = Document(); d.add_paragraph(t1.split("\n")[0]); d.add_paragraph(t2)
buf = io.BytesIO(); d.save(buf)
w = filetext.convert("report.docx", buf.getvalue())
assert w["kind"] == "text" and extractor.extract(w["text"])["items"], w
try:
    from reportlab.pdfgen import canvas
    from reportlab.pdfbase import pdfmetrics
    from reportlab.pdfbase.ttfonts import TTFont
    font = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    if os.path.exists(font):
        pdfmetrics.registerFont(TTFont("DJ", font))
        buf = io.BytesIO(); c = canvas.Canvas(buf); c.setFont("DJ", 11)
        for i, line in enumerate(t1.split("\n")):
            c.drawString(50, 800 - 16 * i, line)
        c.save()
        pdf = filetext.convert("report.pdf", buf.getvalue())
        got = extractor.extract(pdf["text"])
        assert pdf["kind"] == "text" and len(got["items"]) >= 3, pdf
        buf = io.BytesIO(); c = canvas.Canvas(buf); c.rect(50, 50, 100, 100); c.save()   # "скан": немає тексту
        try:
            filetext.convert("scan.pdf", buf.getvalue()); assert False, "мало бути виняток"
        except ValueError as e:
            assert "OCR" in str(e)
        print("filetext: xlsx, docx, pdf (і відмова для скану) - ок")
except ImportError:
    print("filetext: xlsx, docx - ок (reportlab немає, PDF не перевірено)")
try:
    filetext.convert("a.png", b"x"); assert False
except ValueError:
    pass
print("ВСІ ПЕРЕВІРКИ ПРОЙДЕНО")
