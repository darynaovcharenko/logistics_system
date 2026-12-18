import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { STATUS, fmt } from '../labels.js';

export default function Requests() {
  const { user } = useAuth();
  const [items, setItems] = useState([]);
  const [list, setList] = useState([]);
  const [lines, setLines] = useState([]);       // позиції нового запиту
  const [itemId, setItemId] = useState('');
  const [qty, setQty] = useState(10);
  const [comment, setComment] = useState('');
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function load() {
    try {
      setList(await api.get('/requests'));
    } catch (e) {
      setError(e.message);
    }
  }

  useEffect(() => {
    api.get('/items').then((it) => { setItems(it); if (it.length) setItemId(String(it[0].id)); })
      .catch((e) => setError(e.message));
    load();
  }, []);

  function addLine() {
    const item = items.find((i) => String(i.id) === itemId);
    if (!item || qty <= 0) return;
    setLines([...lines, { itemId: item.id, itemName: item.name, uom: item.unitOfMeasure, quantity: qty }]);
  }

  async function send() {
    setError('');
    setMessage('');
    try {
      await api.post('/requests', {
        comment,
        lines: lines.map((l) => ({ itemId: l.itemId, quantity: l.quantity })),
      });
      setMessage('Запит надіслано');
      setLines([]);
      setComment('');
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  async function reject(id) {
    try {
      await api.post(`/requests/${id}/reject`);
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <h1>Запити на постачання МТЗ</h1>
      {error && <div className="error">{error}</div>}
      {message && <div className="ok">{message}</div>}

      {user.role === 'USER' && (
        <div className="card">
          <h2>Новий запит</h2>
          <div className="row">
            <label>Позиція
              <select value={itemId} onChange={(e) => setItemId(e.target.value)}>
                {items.map((i) => <option key={i.id} value={i.id}>{i.name} ({i.unitOfMeasure})</option>)}
              </select>
            </label>
            <label>Кількість
              <input type="number" min="1" value={qty} onChange={(e) => setQty(Number(e.target.value))} />
            </label>
            <button className="gray" onClick={addLine}>Додати до запиту</button>
          </div>
          {lines.length > 0 && (
            <ul>
              {lines.map((l, i) => <li key={i}>{l.itemName}: {l.quantity} {l.uom}</li>)}
            </ul>
          )}
          <label style={{ marginTop: 10 }}>Коментар
            <input value={comment} onChange={(e) => setComment(e.target.value)} />
          </label>
          <button style={{ marginTop: 10 }} onClick={send} disabled={lines.length === 0}>Надіслати запит</button>
        </div>
      )}

      <table>
        <thead><tr><th>№</th><th>Підрозділ</th><th>Позиції</th><th>Коментар</th><th>Статус</th><th>Створено</th><th></th></tr></thead>
        <tbody>
          {list.map((r) => (
            <tr key={r.id}>
              <td>{r.id}</td><td>{r.unitName}</td>
              <td>{r.lines.map((l) => `${l.itemName}: ${fmt(l.quantity, 0)}`).join('; ')}</td>
              <td>{r.comment}</td>
              <td><span className={'badge ' + r.status}>{STATUS[r.status]}</span></td>
              <td>{String(r.createdAt).replace('T', ' ').slice(0, 16)}</td>
              <td>{user.role === 'PLANNER' && r.status === 'NEW' &&
                <button className="small danger" onClick={() => reject(r.id)}>Відхилити</button>}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
