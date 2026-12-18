from datetime import date, timedelta

import numpy as np

ITEMS = [  # назва, одиниця, норма на людину за добу, критичність
    ("Турнікет", "шт", 0.02, 3), ("Бинт", "шт", 0.15, 3), ("Паливо дизельне", "л", 1.2, 3),
    ("Акумулятор для рацій", "шт", 0.03, 2), ("Вода питна", "л", 3.0, 2),
]


def intensity_series(rng, days, base):
    x = np.zeros(days)
    v = base
    for t in range(days):
        v = 0.9 * v + 0.1 * base + rng.normal(0, 0.05)
        x[t] = v
    for _ in range(max(1, days // 40)):
        s = rng.integers(10, days - 6)
        x[s:s + rng.integers(3, 7)] += rng.uniform(0.25, 0.4)
    return np.clip(x, 0.02, 1.0)


def make_dataset(seed=0, units_per_dir=4, directions=("A", "B", "C"), n_items=4, history=120, horizon=7,
                 beta=1.2, dispersion=12.0, anomalies=0):
    rng = np.random.default_rng(seed)
    total = history + horizon
    today = date(2026, 11, 20) - timedelta(days=horizon)       # остання відома доба
    start = today - timedelta(days=history - 1)
    days = [start + timedelta(days=i) for i in range(total)]

    inten = {d: intensity_series(rng, total, rng.uniform(0.25, 0.6)) for d in directions}
    intensity_rows = [{"direction": d, "day": str(days[t]), "value": round(float(inten[d][t]), 3)}
                      for d in directions for t in range(history)]

    series, truth, names = [], {}, {"units": {}, "items": {}}
    uid = 0
    for d in directions:
        for _ in range(units_per_dir):
            uid += 1
            personnel = int(rng.integers(40, 120))
            names["units"][str(uid)] = {"name": f"Частина №{uid}", "direction": d}
            for iid, (name, uom, norm, crit) in enumerate(ITEMS[:n_items], start=1):
                names["items"][str(iid)] = {"name": name, "uom": uom}
                base = norm * personnel
                dow = rng.uniform(0.9, 1.1, size=7)
                y = np.zeros(total)
                for t in range(total):
                    lag_i = inten[d][t - 1] if t > 0 else inten[d][0]
                    mu = base * dow[days[t].weekday()] * np.exp(beta * (lag_i - 0.4))
                    lam = rng.gamma(dispersion, mu / dispersion)
                    y[t] = rng.poisson(lam)
                hist = y[:history].copy()
                if anomalies and rng.random() < anomalies:
                    hist[-1] = hist[-14:].mean() * rng.uniform(4, 6)
                    truth_anomaly = True
                else:
                    truth_anomaly = False
                mean_day = float(hist[-14:].mean()) + 1e-6
                stock = round(mean_day * rng.choice([0.8, 1.5, 2.5, 4, 7, 12]))
                series.append({"unit_id": uid, "item_id": iid, "direction": d, "personnel": personnel,
                               "criticality": crit, "stock": float(stock),
                               "history": [{"day": str(days[t]), "qty": float(hist[t])} for t in range(history)]})
                truth[(uid, iid)] = {"future": y[history:].tolist(), "anomaly": truth_anomaly}
    return {"series": series, "intensity": intensity_rows, "names": names, "truth": truth}
