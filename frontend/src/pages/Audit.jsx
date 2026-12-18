import { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function Audit() {
  const [rows, setRows] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/audit').then(setRows).catch((e) => setError(e.message));
  }, []);

  return (
    <div>
      <h1>Журнал аудиту (останні 100 подій)</h1>
      {error && <div className="error">{error}</div>}
      <table>
        <thead><tr><th>Час</th><th>Хто</th><th>Дія</th><th>Деталі</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.id}>
              <td>{String(r.createdAt).replace('T', ' ').slice(0, 19)}</td>
              <td>{r.who}</td><td>{r.action}</td><td>{r.details}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
