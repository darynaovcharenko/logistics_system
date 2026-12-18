import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { fmt } from '../labels.js';
import Chart from '../components/Chart.jsx';

export default function Dashboard() {
  const [leadTime, setLeadTime] = useState(2);
  const [scenario, setScenario] = useState(1.0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [selected, setSelected] = useState(null);
  const [history, setHistory] = useState([]);
  const [filter, setFilter] = useState('');

  async function load() {
    setLoading(true);
    setError('');
    setSelected(null);
    try {
      const res = await api.get(`/analytics/deficit?leadTime=${leadTime}&scenario=${scenario}`);
      setData(res);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, []);   // при відкритті сторінки одразу рахуємо

  async function select(row) {
    setSelected(row);
    try {
      setHistory(await api.get(`/analytics/history?unitId=${row.unitId}&itemId=${row.itemId}&days=30`));
    } catch (e) {
      setError(e.message);
    }
  }

  const rows = data ? data.rows.filter((r) =>
    (r.unitName + ' ' + r.itemName).toLowerCase().includes(filter.toLowerCase())) : [];
  const m = data && data.metrics;

  return (
    <div>
      <h1>Прогноз споживання та виявлення дефіциту</h1>

      <div className="card row">
        <label>Час доставки, діб
          <input type="number" min="1" max="7" value={leadTime} onChange={(e) => setLeadTime(Number(e.target.value))} />
        </label>
        <label>Сценарій інтенсивності (×)
          <input type="number" min="0.5" max="2" step="0.1" value={scenario} onChange={(e) => setScenario(Number(e.target.value))} />
        </label>
        <button onClick={load} disabled={loading}>{loading ? 'Рахуємо...' : 'Розрахувати'}</button>
        <label>Пошук
          <input value={filter} onChange={(e) => setFilter(e.target.value)} placeholder="підрозділ або позиція" />
        </label>
      </div>

      {error && <div className="error">{error}</div>}

      {m && (
        <div className="metrics" style={{ marginBottom: 16 }}>
          <div className="metric"><b>{fmt(m.wape_model * 100)} %</b><span>WAPE моделі</span></div>
          <div className="metric"><b>{fmt(m.wape_naive * 100)} %</b><span>WAPE наївного прогнозу</span></div>
          <div className="metric"><b>{fmt(m.coverage_before_calibration * 100, 0)} %</b><span>покриття p10–p90 до калібрування</span></div>
          <div className="metric"><b>{data.lastDay}</b><span>оновлення даних</span></div>
        </div>
      )}

      {data && (
        <table>
          <thead>
            <tr>
              <th>Підрозділ</th><th>Напрямок</th><th>Позиція</th><th>Запас</th>
              <th>Днів запасу (DoS)</th><th>Імовірність дефіциту</th><th>Потрібно доставити</th><th>Пріоритет</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.unitId + '-' + r.itemId}
                  className={'clickable ' + (r.pDef >= 0.5 ? 'bad' : r.pDef >= 0.2 ? 'warn' : '') +
                    (selected && selected.unitId === r.unitId && selected.itemId === r.itemId ? ' selected' : '')}
                  onClick={() => select(r)}>
                <td>{r.unitName}</td><td>{r.direction}</td><td>{r.itemName}</td>
                <td>{fmt(r.stock, 0)} {r.uom}</td>
                <td>{fmt(r.dos)}</td>
                <td>{fmt(r.pDef * 100, 0)} %</td>
                <td>{fmt(r.needQty, 0)} {r.uom}</td>
                <td><b>{fmt(r.priority, 2)}</b>{r.anomaly ? ' ⚠' : ''}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {selected && (
        <div className="card" style={{ marginTop: 16 }}>
          <h2>{selected.unitName} — {selected.itemName}</h2>
          <Chart history={history} p10={selected.p10} p50={selected.p50} p90={selected.p90} />
          <p className="hint">Прогноз на найближчі 7 діб: p50 = {selected.p50.map((v) => fmt(v, 0)).join(', ')} {selected.uom}</p>
        </div>
      )}
    </div>
  );
}
