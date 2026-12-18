import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { ROLE } from '../labels.js';

const EMPTY = { email: '', fullName: '', password: '', role: 'USER', unitId: '' };

export default function Users() {
  const [users, setUsers] = useState([]);
  const [units, setUnits] = useState([]);
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function load() {
    try {
      setUsers(await api.get('/users'));
    } catch (e) {
      setError(e.message);
    }
  }

  useEffect(() => {
    load();
    api.get('/units').then(setUnits).catch((e) => setError(e.message));
  }, []);

  function change(field, value) {
    setForm({ ...form, [field]: value });
  }

  async function create(e) {
    e.preventDefault();
    setError('');
    setMessage('');
    try {
      await api.post('/users', { ...form, unitId: form.role === 'USER' && form.unitId ? Number(form.unitId) : null });
      setMessage('Користувача зареєстровано');
      setForm(EMPTY);
      await load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function remove(u) {
    if (!window.confirm(`Видалити користувача ${u.email}?`)) return;
    try {
      await api.del('/users/' + u.id);
      await load();
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <h1>Користувачі системи</h1>
      {error && <div className="error">{error}</div>}
      {message && <div className="ok">{message}</div>}

      <div className="card">
        <h2>Реєстрація нового користувача</h2>
        <form onSubmit={create} className="row">
          <label>Email<input type="email" value={form.email} onChange={(e) => change('email', e.target.value)} required /></label>
          <label>ПІБ<input value={form.fullName} onChange={(e) => change('fullName', e.target.value)} required /></label>
          <label>Пароль (від 8 символів)<input type="password" value={form.password} onChange={(e) => change('password', e.target.value)} required /></label>
          <label>Роль
            <select value={form.role} onChange={(e) => change('role', e.target.value)}>
              {Object.keys(ROLE).map((r) => <option key={r} value={r}>{ROLE[r]}</option>)}
            </select>
          </label>
          {form.role === 'USER' && (
            <label>Підрозділ
              <select value={form.unitId} onChange={(e) => change('unitId', e.target.value)} required>
                <option value="">— виберіть —</option>
                {units.map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
              </select>
            </label>
          )}
          <button type="submit">Зареєструвати</button>
        </form>
      </div>

      <table>
        <thead><tr><th>Email</th><th>ПІБ</th><th>Роль</th><th>Підрозділ</th><th></th></tr></thead>
        <tbody>
          {users.map((u) => (
            <tr key={u.id}>
              <td>{u.email}</td><td>{u.fullName}</td><td>{ROLE[u.role]}</td><td>{u.unitName || '—'}</td>
              <td><button className="small danger" onClick={() => remove(u)}>Видалити</button></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
