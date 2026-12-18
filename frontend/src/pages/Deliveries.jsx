import { Fragment, useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { STATUS, fmt } from '../labels.js';

export default function Deliveries() {
  const { user } = useAuth();
  const [list, setList] = useState([]);
  const [error, setError] = useState('');
  const [open, setOpen] = useState(null);  

  async function load() {
    try {
      setList(await api.get('/deliveries'));
    } catch (e) {
      setError(e.message);
    }
  }
  useEffect(() => { load(); }, []);

  async function change(id, status, share) {
    setError('');
    try {
      await api.post(`/deliveries/${id}/status`, { status, share });
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  const isPlanner = user.role === 'PLANNER';
  const isLogist = user.role === 'LOGIST' || user.role === 'PLANNER';

  return (
    <div>
      <h1>Доставки</h1>
      {error && <div className="error">{error}</div>}
      <table>
        <thead>
          <tr><th>№</th><th>Склад</th><th>Статус</th><th>Відстань</th><th>Зупинки</th><th>Дії</th></tr>
        </thead>
        <tbody>
          {list.map((d) => (
            <Fragment key={d.id}>
              <tr>
                <td>{d.id}</td>
                <td>{d.depotName}</td>
                <td><span className={'badge ' + d.status}>{STATUS[d.status]}</span>
                  {d.status === 'PARTIAL' && ` (${fmt(d.deliveredShare * 100, 0)} %)`}</td>
                <td>{fmt(d.distanceKm)} км</td>
                <td>{d.stops.map((s) => s.unitName).join(' → ')}</td>
                <td>
                  <button className="small gray" onClick={() => setOpen(open === d.id ? null : d.id)}>Деталі</button>{' '}
                  {isPlanner && d.status === 'PROPOSED' && <button className="small" onClick={() => change(d.id, 'CONFIRMED')}>Підтвердити</button>}{' '}
                  {isPlanner && (d.status === 'PROPOSED' || d.status === 'CONFIRMED') &&
                    <button className="small danger" onClick={() => change(d.id, 'CANCELLED')}>Скасувати</button>}
                  {isLogist && d.status === 'CONFIRMED' && <button className="small" onClick={() => change(d.id, 'IN_TRANSIT')}>У дорозі</button>}
                  {isLogist && d.status === 'IN_TRANSIT' && (
                    <>
                      <button className="small" onClick={() => change(d.id, 'DELIVERED')}>Доставлено</button>{' '}
                      <button className="small gray" onClick={() => change(d.id, 'PARTIAL', 0.5)}>Частково (50 %)</button>
                    </>
                  )}
                  {isLogist && d.status === 'PARTIAL' && <button className="small" onClick={() => change(d.id, 'DELIVERED')}>Доставлено решту</button>}
                </td>
              </tr>
              {open === d.id && (
                <tr>
                  <td colSpan="6">
                    {d.stops.map((s) => (
                      <div key={s.seqNo}><b>{s.seqNo}. {s.unitName}:</b> {s.lines.map((l) => `${l.itemName} — ${fmt(l.quantity, 0)}`).join('; ')}</div>
                    ))}
                  </td>
                </tr>
              )}
            </Fragment>
          ))}
        </tbody>
      </table>
      {list.length === 0 && <p>Доставок ще немає. Планувальник створює їх на сторінці «Планування маршрутів».</p>}
    </div>
  );
}
