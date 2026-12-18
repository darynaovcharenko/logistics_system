// графік у SVG історія і прогноз p10-p90
export default function Chart({ history, p10, p50, p90 }) {
  const W = 680, H = 240, PAD = 34;
  const n1 = history.length;
  const n2 = p50.length;
  const total = n1 + n2;
  if (total < 2) return <p>Недостатньо даних для графіка</p>;

  const maxV = Math.max(1, ...history.map((h) => h.qty), ...p90);
  const x = (i) => PAD + (i * (W - 2 * PAD)) / (total - 1);
  const y = (v) => H - PAD - (v / maxV) * (H - 2 * PAD);

  const histPoints = history.map((h, i) => `${x(i)},${y(h.qty)}`).join(' ');
  // смуга невизначеності
  const band = [
    ...p90.map((v, i) => `${x(n1 + i)},${y(v)}`),
    ...p10.map((v, i) => `${x(n1 + i)},${y(v)}`).reverse(),
  ].join(' ');
  const medPoints = [`${x(n1 - 1)},${y(history[n1 - 1] ? history[n1 - 1].qty : 0)}`,
    ...p50.map((v, i) => `${x(n1 + i)},${y(v)}`)].join(' ');

  return (
    <svg width={W} height={H} style={{ background: '#fff', border: '1px solid #dde3e0', borderRadius: 4 }}>
      <line x1={PAD} y1={H - PAD} x2={W - PAD} y2={H - PAD} stroke="#999" />
      <line x1={PAD} y1={PAD} x2={PAD} y2={H - PAD} stroke="#999" />
      <text x={4} y={PAD} fontSize="11">{Math.round(maxV)}</text>
      <text x={4} y={H - PAD} fontSize="11">0</text>
      <line x1={x(n1 - 1)} y1={PAD} x2={x(n1 - 1)} y2={H - PAD} stroke="#c0392b" strokeDasharray="4" />
      <text x={x(n1 - 1) + 4} y={PAD + 8} fontSize="11" fill="#c0392b">сьогодні</text>
      <polygon points={band} fill="#bfd3ee" opacity="0.8" />
      <polyline points={histPoints} fill="none" stroke="#333" strokeWidth="1.5" />
      <polyline points={medPoints} fill="none" stroke="#1f4e9c" strokeWidth="2" />
      <text x={PAD} y={H - 8} fontSize="11">{history[0] ? history[0].day : ''}</text>
      <text x={W - PAD - 60} y={H - 8} fontSize="11">+{n2} днів</text>
      <text x={W - 250} y={16} fontSize="11">чорна — факт; синя — прогноз p50; смуга — p10–p90</text>
    </svg>
  );
}
