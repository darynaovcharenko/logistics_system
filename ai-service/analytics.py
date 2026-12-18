import json
import os
import re

import numpy as np
import pandas as pd
import requests

import forecast

OLLAMA_URL = os.getenv("OLLAMA_URL", "http://localhost:11434")
OLLAMA_MODEL = os.getenv("OLLAMA_MODEL", "qwen2.5:7b")
USE_LLM = os.getenv("USE_LLM", "1") == "1"


def _slope_percent(values: np.ndarray) -> float:
    # нахил тренду за останні дні, % від середнього
    if len(values) < 5 or values.mean() == 0:
        return 0.0
    x = np.arange(len(values))
    k = np.polyfit(x, values, 1)[0]
    return float(100 * k / values.mean())


def _is_anomaly(y: np.ndarray) -> bool:
    # правило MAD
    hist = y[-29:-1]
    if len(hist) < 10:
        return False
    med = float(np.median(hist))
    mad = float(np.median(np.abs(hist - med)))
    scale = 1.4826 * mad if mad > 0 else float(hist.std())
    if scale == 0:
        return False
    return abs(float(y[-1]) - med) / scale > 3.5


def _spearman(a: pd.Series, b: pd.Series) -> float:
    r = a.rank().corr(b.rank())
    return 0.0 if pd.isna(r) else float(r)


def descriptive(payload: dict) -> dict:
    series, inten, calendar = forecast.build_frames(payload)
    trends, anomalies = [], []
    per_item_totals = {}
    norm_by_dir = {}

    for (uid, iid), (meta, y) in series.items():
        v = y.values
        m7, m28 = float(v[-7:].mean()), float(v[-28:].mean())
        change = (m7 / m28 - 1) * 100 if m28 > 0 else 0.0
        trends.append({"unit_id": uid, "item_id": iid, "unit": meta.get("unit_name", str(uid)),
                       "item": meta.get("item_name", str(iid)), "mean7": round(m7, 2), "mean28": round(m28, 2),
                       "change_pct": round(change, 1), "slope_pct": round(_slope_percent(v[-28:]), 1)})
        if _is_anomaly(v):
            hist = v[-29:-1]
            anomalies.append({"unit_id": uid, "item_id": iid, "unit": meta.get("unit_name", str(uid)),
                              "item": meta.get("item_name", str(iid)), "last": float(v[-1]),
                              "median": round(float(np.median(hist)), 2)})
        # сума за 28 днів для ABC
        per_item_totals.setdefault(iid, {"name": meta.get("item_name", str(iid)), "units": []})
        per_item_totals[iid]["units"].append((meta.get("unit_name", str(uid)), float(v[-28:].sum())))
        # ряд / середнє 
        norm_by_dir.setdefault(meta["direction"], []).append(pd.Series(v / (v.mean() + 1e-9), index=calendar))

    # кореляція Спірмена
    correlation = []
    for d, lst in norm_by_dir.items():
        total = pd.concat(lst, axis=1).mean(axis=1)
        best_lag, best_r = 0, -2.0
        for lag in range(0, 4):
            r = _spearman(inten[d].shift(lag).dropna(), total.loc[inten[d].shift(lag).dropna().index])
            if r > best_r:
                best_lag, best_r = lag, r
        correlation.append({"direction": d, "rho": round(best_r, 2), "lag_days": best_lag,
                            "intensity_now": round(float(inten[d].values[-1]), 2)})

    # ABC
    abc = []
    for iid, info in per_item_totals.items():
        rows = sorted(info["units"], key=lambda t: -t[1])
        total = sum(t[1] for t in rows) or 1.0
        acc, a_units = 0.0, []
        for name, val in rows:
            if acc >= 0.7:
                break
            a_units.append({"unit": name, "share_pct": round(100 * val / total, 1)})
            acc += val / total
        abc.append({"item_id": iid, "item": info["name"], "a_units": a_units})

    trends.sort(key=lambda t: -abs(t["change_pct"]))
    return {"trends": trends[:10], "anomalies": anomalies, "correlation": correlation, "abc": abc}


def build_facts(fc: dict, desc: dict, names: dict, lead: int, scenario: float) -> dict:
    rows = []
    for r in fc["results"]:
        u = names["units"].get(r["unit_id"], {})
        it = names["items"].get(r["item_id"], {})
        rows.append({"unit": u.get("name", str(r["unit_id"])), "direction": u.get("direction", "?"),
                     "item": it.get("name", str(r["item_id"])), "uom": it.get("uom", ""),
                     "stock": r.get("stock"), "dos": r["dos"], "p_def_pct": round(100 * r["p_def"]),
                     "need": r["need_qty"], "priority": r["priority"]})
    critical = [x for x in rows if x["p_def_pct"] >= 50 or x["dos"] < lead]
    critical.sort(key=lambda x: -x["priority"])

    directions = {}
    for x in rows:
        d = directions.setdefault(x["direction"], {"direction": x["direction"], "pairs": 0, "critical": 0})
        d["pairs"] += 1
    for x in critical:
        directions[x["direction"]]["critical"] += 1
    corr = {c["direction"]: c for c in desc["correlation"]}
    for d in directions.values():
        c = corr.get(d["direction"])
        if c:
            d["intensity"] = c["intensity_now"]
            d["rho"] = c["rho"]

    need_by_item = {}
    for x in critical:
        e = need_by_item.setdefault(x["item"], {"item": x["item"], "uom": x["uom"], "need": 0})
        e["need"] += x["need"]

    return {"date": fc["last_day"], "lead_time_days": lead, "scenario": scenario,
            "totals": {"pairs": len(rows), "critical": len(critical)},
            "critical": critical[:5], "directions": sorted(directions.values(), key=lambda d: d["direction"]),
            "need_by_item": list(need_by_item.values()),
            "anomalies": [{"unit": a["unit"], "item": a["item"], "last": a["last"], "median": a["median"]}
                          for a in desc["anomalies"][:5]]}


def fmt(x) -> str:
    x = float(x)
    return str(int(round(x))) if abs(x - round(x)) < 0.05 else f"{x:.1f}"


def template_summary(f: dict) -> str:
    t = f["totals"]
    parts = [f"Станом на {f['date']} проаналізовано {t['pairs']} пар «підрозділ - позиція» "
             f"(доставка {f['lead_time_days']} діб, сценарій інтенсивності ×{fmt(f['scenario'])}). "]
    if t["critical"] == 0:
        parts.append("Критичних дефіцитів не виявлено.")
    else:
        parts.append(f"Критичний дефіцит прогнозується у {t['critical']} парах.")
        for x in f["critical"][:3]:
            parts.append(f" {x['unit']}, {x['item'].lower()}: запасу вистачить на {fmt(x['dos'])} діб, "
                         f"імовірність дефіциту {x['p_def_pct']} %, потрібно довезти приблизно {fmt(x['need'])} {x['uom']}.")
    worst = sorted(f["directions"], key=lambda d: -d["critical"])
    if worst and worst[0]["critical"] > 0:
        d = worst[0]
        parts.append(f" Найбільше проблемних пар на напрямку {d['direction']}: {d['critical']} з {d['pairs']}.")
    if f["anomalies"]:
        a = f["anomalies"][0]
        parts.append(f" Увага: у підрозділі «{a['unit']}» споживання «{a['item'].lower()}» за останню добу ({fmt(a['last'])}) "
                     f"різко відрізняється від типового ({fmt(a['median'])}) - перевірте звіт.")
    return "".join(parts)


def numbers_in(obj) -> set:
    found = set()

    def walk(o):
        if isinstance(o, dict):
            for v in o.values():
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)
        elif isinstance(o, (int, float)):
            found.add(round(float(o), 3))
        elif isinstance(o, str):
            for m in re.findall(r"\d+(?:[.,]\d+)?", o):
                found.add(round(float(m.replace(",", ".")), 3))
    walk(obj)
    return found


def _close(x, allowed):
    return any(abs(x - a) <= 0.051 or abs(x - round(a)) < 1e-6 for a in allowed)


def ungrounded(text: str, facts: dict) -> list:
    # числа з тексту, яких немає у фактах
    rows = facts.get("critical", []) + facts.get("anomalies", [])
    global_nums = numbers_in({k: facts[k] for k in ("date", "lead_time_days", "scenario", "totals") if k in facts})
    unit_nums = numbers_in([r["unit"] for r in rows])
    other_nums = numbers_in({"d": facts.get("directions", []), "n": facts.get("need_by_item", [])})
    bad = []
    for sentence in re.split(r"(?<=[.!?])\s+", text):
        low = sentence.lower()
        by_unit = [r for r in rows if r["unit"] in sentence]
        both = [r for r in by_unit if r["item"].lower() in low]
        chosen = both or by_unit
        if chosen:
            allowed = global_nums | numbers_in(chosen) | unit_nums
        else:
            allowed = global_nums | other_nums | unit_nums
            if not rows:
                allowed = numbers_in(facts)
        for m in re.findall(r"\d+(?:[.,]\d+)?", sentence):
            if not _close(round(float(m.replace(",", ".")), 3), allowed):
                bad.append(m)
    return bad


LLM_SYSTEM = (
    "Ти - аналітик логістичного штабу. Тобі дають ФАКТИ у форматі JSON. "
    "Напиши короткий висновок українською (до 120 слів) для планувальника. "
    "Використовуй ЛИШЕ числа з фактів, нічого не обчислюй і не вигадуй. "
    "Спочатку найгостріші дефіцити, потім напрямки, наприкінці - рекомендація, кому доставляти першим."
)


def call_llm(system: str, user: str) -> str:
    r = requests.post(f"{OLLAMA_URL}/api/chat", timeout=180, json={
        "model": OLLAMA_MODEL, "stream": False, "options": {"temperature": 0.2},
        "messages": [{"role": "system", "content": system}, {"role": "user", "content": user}]})
    r.raise_for_status()
    return r.json()["message"]["content"].strip()


def summarize(facts: dict, llm=None) -> dict:
    # мовна модель, при вигаданих числах - шаблон
    llm = llm or call_llm
    if USE_LLM:
        try:
            text = llm(LLM_SYSTEM, json.dumps(facts, ensure_ascii=False))
            bad = ungrounded(text, facts)
            if not bad:
                return {"text": text, "method": "llm", "ungrounded": []}
            return {"text": template_summary(facts), "method": "template", "ungrounded": bad,
                    "note": "модель навела числа, яких немає у даних; показано шаблонний підсумок"}
        except Exception as e:
            return {"text": template_summary(facts), "method": "template", "ungrounded": [],
                    "note": f"мовна модель недоступна: {type(e).__name__}"}
    return {"text": template_summary(facts), "method": "template", "ungrounded": []}


def rule_answer(question: str, f: dict) -> str:
    q = question.lower()
    if "аномал" in q or "незвич" in q or "різк" in q:
        if not f["anomalies"]:
            return "Аномальних значень споживання за останню добу не виявлено."
        return "Аномалії: " + "; ".join(f"{a['unit']}, {a['item'].lower()} - {fmt(a['last'])} проти типових {fmt(a['median'])}"
                                         for a in f["anomalies"]) + "."
    if "напрям" in q or "лбз" in q:
        return "За напрямками: " + "; ".join(f"{d['direction']} - {d['critical']} критичних пар із {d['pairs']}"
                                              for d in f["directions"]) + "."
    if "довез" in q or "потреб" in q or "потріб" in q or "треб" in q:
        if not f["need_by_item"]:
            return "Додаткова доставка не потрібна."
        return "Потрібно довезти: " + "; ".join(f"{n['item'].lower()} - {fmt(n['need'])} {n['uom']}"
                                                 for n in f["need_by_item"]) + "."
    if "дефіц" in q or "критич" in q or "перш" in q or "де " in q:
        if not f["critical"]:
            return "Критичних дефіцитів немає."
        return "Найпріоритетніші: " + "; ".join(f"{x['unit']} ({x['item'].lower()}, запасу на {fmt(x['dos'])} діб)"
                                                 for x in f["critical"][:3]) + "."
    return ("Не можу відповісти на це за наявними даними. Спробуйте запитати про дефіцит, напрямки, "
            "аномалії або скільки потрібно довезти.")


def answer(question: str, facts: dict, llm=None) -> dict:
    llm = llm or call_llm
    if USE_LLM:
        try:
            text = llm("Відповідай коротко українською, лише за наданими фактами (JSON). Якщо відповіді "
                       "у фактах немає - так і скажи. Не вигадуй чисел.",
                       "ФАКТИ: " + json.dumps(facts, ensure_ascii=False) + "\nЗАПИТАННЯ: " + question)
            bad = ungrounded(text, facts)
            if not bad:
                return {"text": text, "method": "llm", "ungrounded": []}
            return {"text": rule_answer(question, facts), "method": "rules", "ungrounded": bad}
        except Exception:
            pass
    return {"text": rule_answer(question, facts), "method": "rules", "ungrounded": []}


def analyze(payload: dict) -> dict:
    lead = int(payload.get("lead_time_days", 2))
    scenario = float(payload.get("scenario", 1.0))
    fc = forecast.run(payload)
    stock = {(s["unit_id"], s["item_id"]): s["stock"] for s in payload["series"]}
    for r in fc["results"]:
        r["stock"] = stock[(r["unit_id"], r["item_id"])]
    for s in payload["series"]:
        nm = payload.get("names", {})
        s["unit_name"] = nm.get("units", {}).get(str(s["unit_id"]), {}).get("name", str(s["unit_id"]))
        s["item_name"] = nm.get("items", {}).get(str(s["item_id"]), {}).get("name", str(s["item_id"]))
    desc = descriptive(payload)
    names = {"units": {int(k): v for k, v in payload.get("names", {}).get("units", {}).items()},
             "items": {int(k): v for k, v in payload.get("names", {}).get("items", {}).items()}}
    facts = build_facts(fc, desc, names, lead, scenario)
    return {"facts": facts, "insights": desc, "summary": summarize(facts), "forecast_metrics": fc["metrics"]}
