import math
from datetime import timedelta

import numpy as np
import pandas as pd
from sklearn.ensemble import GradientBoostingRegressor

HORIZON = 7
MIN_HISTORY = 40           
QUANTILES = (0.1, 0.5, 0.9)
Z90 = 1.2816               # квантиль для 90 %


def phi(x: float) -> float:
    return 0.5 * (1 + math.erf(x / math.sqrt(2)))


def build_frames(payload: dict):
    all_days = []
    for s in payload["series"]:
        all_days += [h["day"] for h in s["history"]]
    if not all_days:
        raise ValueError("Немає історії споживання")
    first, last = pd.to_datetime(min(all_days)), pd.to_datetime(max(all_days))
    calendar = pd.date_range(first, last, freq="D")

    series = {}
    for s in payload["series"]:
        y = pd.Series(0.0, index=calendar)
        for h in s["history"]:
            y[pd.to_datetime(h["day"])] = h["qty"]
        series[(s["unit_id"], s["item_id"])] = (s, y)

    intensity = {}
    for row in payload["intensity"]:
        intensity.setdefault(row["direction"], {})[pd.to_datetime(row["day"])] = row["value"]
    inten = {}
    for d, vals in intensity.items():
        inten[d] = pd.Series(vals).reindex(calendar).ffill().bfill().fillna(0.5)
    return series, inten, calendar


def features(y_hist: np.ndarray, t: int, day, inten_now: float, inten_prev: float, personnel: float, scale: float):
    lag1 = y_hist[t - 1] / scale
    lag7 = y_hist[t - 7] / scale
    mean7 = y_hist[t - 7:t].mean() / scale
    mean28 = y_hist[max(0, t - 28):t].mean() / scale
    return [lag1, lag7, mean7, mean28, day.weekday(), inten_now, inten_prev, personnel / 100.0]


def make_training(series, inten, calendar, last_idx):
    X, Y = [], []
    for (uid, iid), (meta, y) in series.items():
        arr = y.values
        scale = arr[:last_idx + 1].mean() + 1e-6
        it = inten[meta["direction"]].values
        for t in range(28, last_idx + 1):
            X.append(features(arr, t, calendar[t], it[t], it[t - 1], meta["personnel"], scale))
            Y.append(arr[t] / scale)
    return np.array(X), np.array(Y)


def fit_models(X, Y):
    models = {}
    for q in QUANTILES:
        m = GradientBoostingRegressor(loss="quantile", alpha=q, n_estimators=80, max_depth=3,
                                      learning_rate=0.1, random_state=0)
        m.fit(X, Y)
        models[q] = m
    return models


def forecast_series(models, meta, y: pd.Series, inten_series: pd.Series, origin_idx: int, calendar, scenario: float):
    arr = list(y.values[:origin_idx + 1])
    scale = np.mean(arr) + 1e-6
    it_hist = inten_series.values
    future_it = min(1.0, float(np.mean(it_hist[max(0, origin_idx - 2):origin_idx + 1])) * scenario)  # інтенсивність * сценарій
    prev_it = it_hist[origin_idx]
    p10, p50, p90 = [], [], []
    for step in range(1, HORIZON + 1):
        t = origin_idx + step
        day = calendar[origin_idx] + timedelta(days=step)
        feats = features(np.array(arr), len(arr), day, future_it, prev_it, meta["personnel"], scale)
        preds = sorted(max(0.0, float(models[q].predict([feats])[0])) * scale for q in QUANTILES)
        p10.append(preds[0]); p50.append(preds[1]); p90.append(preds[2])
        arr.append(preds[1])      #підставляємо медіану прогнозу
        prev_it = future_it
    return p10, p50, p90


def wape(actual, pred):
    actual, pred = np.array(actual), np.array(pred)
    return float(np.abs(actual - pred).sum() / (np.abs(actual).sum() + 1e-9))


def evaluate(series, inten, calendar):
    # перевірка на останніх 7 днях
    last_idx = len(calendar) - 1
    origin = last_idx - HORIZON
    X, Y = make_training(series, inten, calendar, origin)
    models = fit_models(X, Y)
    act, pm, pn, inside, total, scores = [], [], [], 0, 0, []
    for (uid, iid), (meta, y) in series.items():
        p10, p50, p90 = forecast_series(models, meta, y, inten[meta["direction"]], origin, calendar, 1.0)
        actual = y.values[origin + 1:origin + 1 + HORIZON]
        naive = y.values[origin + 1 - 7:origin + 1 - 7 + HORIZON]
        scale = y.values[:origin + 1].mean() + 1e-6
        act += list(actual); pm += p50; pn += list(naive)
        for a, lo, hi in zip(actual, p10, p90):
            total += 1
            inside += int(lo <= a <= hi)
            scores.append(max(lo - a, a - hi) / scale)      # наскільки реальне значення вийшло за інтервал
    n = len(scores)
    level = min(1.0, (n + 1) * 0.8 / n)
    qhat = float(np.quantile(scores, level))
    return {"wape_model": round(wape(act, pm), 3), "wape_naive": round(wape(act, pn), 3),
            "coverage_before_calibration": round(inside / max(total, 1), 3), "conformal_qhat": round(qhat, 3),
            "test_days": HORIZON}


def simple_forecast(y: pd.Series, scenario: float):
    last = y.values[-14:]
    mu, sd = float(last.mean()) * scenario, float(last.std())
    return [max(0, mu - Z90 * sd)] * HORIZON, [mu] * HORIZON, [mu + Z90 * sd] * HORIZON


def run(payload: dict) -> dict:
    lead = int(payload.get("lead_time_days", 2))
    scenario = float(payload.get("scenario", 1.0))
    series, inten, calendar = build_frames(payload)
    last_idx = len(calendar) - 1
    metrics = None
    models = None
    if len(calendar) >= MIN_HISTORY:
        metrics = evaluate(series, inten, calendar)
        X, Y = make_training(series, inten, calendar, last_idx)
        models = fit_models(X, Y)

    results = []
    for (uid, iid), (meta, y) in series.items():
        if models is not None:
            p10, p50, p90 = forecast_series(models, meta, y, inten[meta["direction"]], last_idx, calendar, scenario)
            # калібрування інтервалу під покриття 80 %
            if payload.get("calibrate", True):
                q_abs = metrics["conformal_qhat"] * (y.values.mean() + 1e-6)
                p10 = [min(max(0.0, lo - q_abs), m) for lo, m in zip(p10, p50)]
                p90 = [max(hi + q_abs, m) for hi, m in zip(p90, p50)]
        else:
            p10, p50, p90 = simple_forecast(y, scenario)

        stock = float(meta["stock"])
        mu = float(np.mean(p50)) + 1e-9
        dos = stock / mu                                   
        # розкид з інтервалу p10-p90
        sigma_t = [max((h - l) / (2 * Z90), 0.05 * m + 1e-6) for l, m, h in zip(p10, p50, p90)]
        L = max(1, min(lead, HORIZON))
        mean_L = sum(p50[:L])
        sigma_L = math.sqrt(sum(s * s for s in sigma_t[:L]))
        p_def = 1 - phi((stock - mean_L) / sigma_L)       
        sigma_H = math.sqrt(sum(s * s for s in sigma_t))
        need = max(0.0, sum(p50) + Z90 * sigma_H - stock)  # скільки не вистачає на 7 днів із запасом

        # аномалія
        hist = y.values[:-1]
        anomaly = bool(hist.std() > 0 and abs(y.values[-1] - hist.mean()) > 3 * hist.std())

        K = meta["criticality"] / 3.0
        Q = min(1.0, need / (sum(p50) + 1e-9))
        I = float(inten[meta["direction"]].values[-1])
        A = 1.0 if anomaly else 0.0
        priority = 0.25 * K + 0.35 * p_def + 0.15 * Q + 0.15 * I + 0.10 * A   # формула 4.10

        results.append({
            "unit_id": uid, "item_id": iid,
            "p10": [round(v, 2) for v in p10], "p50": [round(v, 2) for v in p50], "p90": [round(v, 2) for v in p90],
            "dos": round(float(dos), 2), "p_def": round(float(p_def), 3), "priority": round(float(priority), 3),
            "need_qty": math.ceil(need), "anomaly": anomaly,
        })
    results.sort(key=lambda r: r["priority"], reverse=True)
    return {"metrics": metrics, "results": results, "last_day": str(calendar[-1].date())}
