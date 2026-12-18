import { useEffect, useState } from 'react';
import { api } from '../api.js';

// сторінка аналітики
export default function Insights() {
  const [leadTime, setLeadTime] = useState(2);
  const [scenario, setScenario] = useState(1.0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState(null);

  async function load() {
    setLoading(true);
    setError('');
    setAnswer(null);
    try {
      setData(await api.get(`/analytics/insights?leadTime=${leadTime}&scenario=${scenario}`));
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, []);

  async function ask(e) {
    e.preventDefault();
    if (!question.trim()) return;
    try {
      setAnswer(await api.post('/analytics/ask', { question, facts: data.facts }));
    } catch (err) {
      setError(err.message);
    }
  }

  const ins = data && data.insights;
  const summary = data && data.summary;

  return (
    <div>
      <h1>Аналітика та пояснення</h1>

      <div className="card row">
        <label>Час доставки, діб
          <input type="number" min="1" max="7" value={leadTime} onChange={(e) => setLeadTime(Number(e.target.value))} />
        </label>
        <label>Сценарій інтенсивності (×)
          <input type="number" min="0.5" max="2" step="0.1" value={scenario} onChange={(e) => setScenario(Number(e.target.value))} />
        </label>
        <button onClick={load} disabled={loading}>{loading ? 'Аналізуємо...' : 'Оновити'}</button>
      </div>

      {error && <p className="error">{error}</p>}

      {summary && (
        <div className="card">
          <h2>Підсумок для планувальника</h2>
          <p>{summary.text}</p>
          <p className="muted">
            Джерело тексту: {summary.method === 'llm' ? 'мовна модель (числа перевірено за даними)' : 'шаблон'}
            {summary.note ? ` - ${summary.note}` : ''}
          </p>
        </div>
      )}

      {data && (
        <div className="card">
          <h2>Запитання до даних</h2>
          <form className="row" onSubmit={ask}>
            <input style={{ flex: 1 }} value={question} onChange={(e) => setQuestion(e.target.value)}
                   placeholder="Наприклад: де найбільший дефіцит? скільки потрібно довезти?" />
            <button type="submit">Запитати</button>
          </form>
          {answer && <p><b>Відповідь:</b> {answer.text} <span className="muted">({answer.method === 'llm' ? 'модель' : 'правила'})</span></p>}
        </div>
      )}

      {ins && (
        <>
          <div className="card">
            <h2>Зв'язок споживання з інтенсивністю за напрямками</h2>
            <table>
              <thead><tr><th>Напрямок</th><th>Інтенсивність зараз</th><th>Кореляція Спірмена</th><th>Запізнення, діб</th></tr></thead>
              <tbody>
                {ins.correlation.map((c) => (
                  <tr key={c.direction}><td>{c.direction}</td><td>{c.intensity_now}</td><td>{c.rho}</td><td>{c.lag_days}</td></tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="card">
            <h2>Найбільші зміни споживання (7 діб проти 28)</h2>
            <table>
              <thead><tr><th>Підрозділ</th><th>Позиція</th><th>Середнє 7 діб</th><th>Середнє 28 діб</th><th>Зміна, %</th></tr></thead>
              <tbody>
                {ins.trends.map((t) => (
                  <tr key={t.unit_id + '-' + t.item_id}>
                    <td>{t.unit}</td><td>{t.item}</td><td>{t.mean7}</td><td>{t.mean28}</td><td>{t.change_pct}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="card">
            <h2>Аномальні значення за останню добу</h2>
            {ins.anomalies.length === 0 ? <p>Не виявлено.</p> : (
              <table>
                <thead><tr><th>Підрозділ</th><th>Позиція</th><th>Остання доба</th><th>Типове (медіана)</th></tr></thead>
                <tbody>
                  {ins.anomalies.map((a) => (
                    <tr key={a.unit_id + '-' + a.item_id}><td>{a.unit}</td><td>{a.item}</td><td>{a.last}</td><td>{a.median}</td></tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="card">
            <h2>ABC-аналіз: підрозділи, що дають 70 % споживання позиції</h2>
            {ins.abc.map((a) => (
              <p key={a.item_id}><b>{a.item}:</b> {a.a_units.map((u) => `${u.unit} (${u.share_pct} %)`).join(', ')}</p>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
