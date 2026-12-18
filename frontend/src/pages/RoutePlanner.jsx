import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { STATUS, fmt } from '../labels.js';
import RouteMap from '../components/RouteMap.jsx';

export default function RoutePlanner() {
  const [leadTime, setLeadTime] = useState(2);
  const [minProb, setMinProb] = useState(0.2);
  const [result, setResult] = useState(null);
  const [zones, setZones] = useState([]);
  const [units, setUnits] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    api.get('/risk-zones').then(setZones).catch((e) => setError(e.message));
    api.get('/units').then(setUnits).catch((e) => setError(e.message));
  }, []);

  async function plan() {
    setLoading(true);
    setError('');
    try {
      setResult(await api.post('/routes/plan', { leadTimeDays: leadTime, minProbability: minProb }));
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  async function setStatus(id, status) {
    try {
      const updated = await api.post(`/deliveries/${id}/status`, { status });
      setResult({ ...result, deliveries: result.deliveries.map((d) => (d.id === id ? updated : d)) });
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <h1>Планування маршрутів доставки</h1>
      <div className="card row">
        <label>Час доставки, діб
          <input type="number" min="1" max="7" value={leadTime} onChange={(e) => setLeadTime(Number(e.target.value))} />
        </label>
        <label>Мінімальна імовірність дефіциту
          <input type="number" min="0" max="1" step="0.05" value={minProb} onChange={(e) => setMinProb(Number(e.target.value))} />
        </label>
        <button onClick={plan} disabled={loading}>{loading ? 'Рахуємо маршрути...' : 'Побудувати маршрути'}</button>
      </div>
      {error && <div className="error">{error}</div>}

      {result && (
        <>
          <div className="ok">
            {result.message}. Розв'язувач: <b>{result.solver}</b>.
            {result.droppedUnits.length > 0 && ' Не охоплені (бракує транспорту): ' + result.droppedUnits.join(', ') + '.'}
          </div>
          <div className="card">
            <RouteMap deliveries={result.deliveries} zones={zones} units={units} />
            <p className="hint">Квадрат позначає склад, пронумеровані кола — підрозділи в послідовності доставки МТЗ, а червона зона вказує на ділянку з підвищеним ризиком.</p>
          </div>
          {result.deliveries.map((d) => (
            <div className="card" key={d.id}>
              <div className="row" style={{ alignItems: 'center' }}>
                <h2 style={{ margin: 0 }}>Доставка №{d.id} зі складу «{d.depotName}»</h2>
                <span className={'badge ' + d.status}>{STATUS[d.status]}</span>
                <span>{fmt(d.distanceKm)} км</span>
                {d.status === 'PROPOSED' && (
                  <>
                    <button className="small" onClick={() => setStatus(d.id, 'CONFIRMED')}>Підтвердити</button>
                    <button className="small danger" onClick={() => setStatus(d.id, 'CANCELLED')}>Скасувати</button>
                  </>
                )}
              </div>
              <table style={{ marginTop: 10 }}>
                <thead><tr><th>№</th><th>Підрозділ</th><th>Що доставити</th></tr></thead>
                <tbody>
                  {d.stops.map((s) => (
                    <tr key={s.seqNo}>
                      <td>{s.seqNo}</td><td>{s.unitName}</td>
                      <td>{s.lines.map((l) => `${l.itemName}: ${fmt(l.quantity, 0)}`).join('; ')}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ))}
        </>
      )}
    </div>
  );
}
