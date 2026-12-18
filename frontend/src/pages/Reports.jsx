import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { STATUS } from '../labels.js';

export default function Reports() {
  const { user } = useAuth();
  const [list, setList] = useState([]);
  const [file, setFile] = useState(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [detail, setDetail] = useState(null);
  const [json, setJson] = useState('');
  const [busy, setBusy] = useState(false);

  const canFix = user.role === 'OPERATOR' || user.role === 'PLANNER';

  async function load() {
    try {
      setList(await api.get('/reports'));
    } catch (e) {
      setError(e.message);
    }
  }
  useEffect(() => { load(); }, []);

  async function upload(e) {
    e.preventDefault();
    if (!file) return;
    setError('');
    setMessage('');
    setBusy(true);
    try {
      const form = new FormData();
      form.append('file', file);
      const r = await api.post('/reports/upload', form);
      setMessage(`Файл оброблено. Статус: ${STATUS[r.status]} (метод: ${r.method})`);
      setFile(null);
      e.target.reset();
      await load();
      await open(r.id);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function open(id) {
    try {
      const d = await api.get('/reports/' + id);
      setDetail(d);
      try {
        setJson(JSON.stringify(JSON.parse(d.structuredJson), null, 2));   // гарний вигляд JSON
      } catch (e) {
        setJson(d.structuredJson || '');
      }
    } catch (e) {
      setError(e.message);
    }
  }

  async function save() {
    setError('');
    setMessage('');
    try {
      const r = await api.put(`/reports/${detail.info.id}/fix`, { structuredJson: json });
      setMessage(`Збережено. Статус: ${STATUS[r.status]}`);
      await load();
      await open(r.id);
    } catch (e) {
      setError(e.message);
    }
  }

  async function reject() {
    try {
      await api.post(`/reports/${detail.info.id}/reject`);
      setMessage('Звіт відхилено');
      await load();
      await open(detail.info.id);
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <h1>Звіти про залишки та витрату МТЗ</h1>

      <div className="card">
        <form onSubmit={upload} className="row">
          <label>Файл звіту (.txt, .docx, .pdf — довільний текст; .csv, .xlsx — таблиця)
            <input type="file" accept=".txt,.csv,.xlsx,.docx,.pdf" onChange={(e) => setFile(e.target.files[0])} />
          </label>
          <button type="submit" disabled={!file || busy}>{busy ? 'Обробка...' : 'Завантажити та обробити'}</button>
        </form>
      </div>

      {message && <div className="ok">{message}</div>}
      {error && <div className="error">{error}</div>}

      <table>
        <thead><tr><th>№</th><th>Файл</th><th>Підрозділ</th><th>Статус</th><th>Метод</th><th>Довіра</th><th>Дата</th><th></th></tr></thead>
        <tbody>
          {list.map((r) => (
            <tr key={r.id}>
              <td>{r.id}</td><td>{r.filename}</td><td>{r.unitName || '—'}</td>
              <td><span className={'badge ' + r.status}>{STATUS[r.status]}</span></td>
              <td>{r.method}</td><td>{r.confidence !== null ? r.confidence : '—'}</td>
              <td>{String(r.createdAt).replace('T', ' ').slice(0, 16)}</td>
              <td><button className="small gray" onClick={() => open(r.id)}>Відкрити</button></td>
            </tr>
          ))}
        </tbody>
      </table>

      {detail && (
        <div className="card" style={{ marginTop: 16 }}>
          <h2>Звіт №{detail.info.id}: {detail.info.filename}</h2>
          <p>Статус: <span className={'badge ' + detail.info.status}>{STATUS[detail.info.status]}</span></p>
          {detail.info.errors && <div className="error"><b>Причини карантину:</b>{'\n'}{detail.info.errors}</div>}
          <h3>Вихідний текст</h3>
          <pre className="raw">{detail.rawText}</pre>
          <h3>Структуровані дані (JSON)</h3>
          <textarea rows="14" value={json} onChange={(e) => setJson(e.target.value)}
                    readOnly={!canFix || detail.info.status === 'VALIDATED'} />
          {canFix && detail.info.status !== 'VALIDATED' && (
            <div className="row" style={{ marginTop: 10 }}>
              <button onClick={save}>Зберегти та перевірити</button>
              {detail.info.status !== 'REJECTED' && <button className="danger" onClick={reject}>Відхилити звіт</button>}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
