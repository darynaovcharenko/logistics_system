import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { fmt } from '../labels.js';

export default function Stock() {
  const { user } = useAuth();
  const [units, setUnits] = useState([]);
  const [unitId, setUnitId] = useState('');
  const [rows, setRows] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/units').then(setUnits).catch((e) => setError(e.message));
  }, []);

  useEffect(() => {
    const q = unitId ? `?unitId=${unitId}` : '';
    api.get('/stock' + q).then(setRows).catch((e) => setError(e.message));
  }, [unitId]);

  return (
    <div>
      <h1>Поточні запаси</h1>
      {error && <div className="error">{error}</div>}
      {user.role !== 'USER' && (
        <div className="card row">
          <label>Підрозділ
            <select value={unitId} onChange={(e) => setUnitId(e.target.value)}>
              <option value="">Усі</option>
              {units.map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
            </select>
          </label>
        </div>
      )}
      <table>
        <thead><tr><th>Підрозділ</th><th>Позиція</th><th>Кількість</th><th>Оновлено</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.unitId + '-' + r.itemId}>
              <td>{r.unitName}</td><td>{r.itemName}</td>
              <td>{fmt(r.quantity, 0)} {r.uom}</td>
              <td>{String(r.updatedAt).replace('T', ' ').slice(0, 16)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
