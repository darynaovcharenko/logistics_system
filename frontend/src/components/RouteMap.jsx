// схематична карта
const COLORS = ['#1f77b4', '#d62728', '#2ca02c', '#9467bd', '#ff7f0e', '#17becf'];

export default function RouteMap({ deliveries = [], zones = [], units = [] }) {
  const W = 700, H = 420, PAD = 30;

  // межі карти
  const pts = [];
  units.forEach((u) => pts.push([u.lat, u.lon]));
  deliveries.forEach((d) => {
    pts.push([d.depotLat, d.depotLon]);
    d.stops.forEach((s) => pts.push([s.lat, s.lon]));
  });
  zones.forEach((z) => pts.push([z.lat, z.lon]));
  if (pts.length === 0) return <p>Немає даних для карти</p>;

  const lats = pts.map((p) => p[0]);
  const lons = pts.map((p) => p[1]);
  const minLat = Math.min(...lats) - 0.1, maxLat = Math.max(...lats) + 0.1;
  const minLon = Math.min(...lons) - 0.1, maxLon = Math.max(...lons) + 0.1;
  const k = Math.cos((((minLat + maxLat) / 2) * Math.PI) / 180);    // поправка довготи на широту
  const spanX = (maxLon - minLon) * k, spanY = maxLat - minLat;
  const scale = Math.min((W - 2 * PAD) / spanX, (H - 2 * PAD) / spanY);
  const px = (lon) => PAD + (lon - minLon) * k * scale;
  const py = (lat) => H - PAD - (lat - minLat) * scale;

  return (
    <svg width={W} height={H} style={{ background: '#eef3ef', border: '1px solid #cdd8d1', borderRadius: 4 }}>
      {zones.map((z) => (
        <g key={z.id}>
          <circle cx={px(z.lon)} cy={py(z.lat)} r={(z.radiusKm / 111) * scale}
                  fill="#f2a1a1" opacity="0.45" stroke="#b33" strokeDasharray="4" />
          <text x={px(z.lon)} y={py(z.lat)} fontSize="11" textAnchor="middle" fill="#933">ризик</text>
        </g>
      ))}
      {units.map((u) => (
        <g key={'u' + u.id}>
          <circle cx={px(u.lon)} cy={py(u.lat)} r="5" fill="#fff" stroke="#555" />
          <text x={px(u.lon) + 7} y={py(u.lat) + 4} fontSize="11" fill="#444">{u.name}</text>
        </g>
      ))}
      {deliveries.map((d, i) => {
        const color = COLORS[i % COLORS.length];
        const path = [[d.depotLat, d.depotLon], ...d.stops.map((s) => [s.lat, s.lon]), [d.depotLat, d.depotLon]];
        return (
          <g key={d.id}>
            <polyline points={path.map((p) => `${px(p[1])},${py(p[0])}`).join(' ')}
                      fill="none" stroke={color} strokeWidth="2.5" />
            <rect x={px(d.depotLon) - 7} y={py(d.depotLat) - 7} width="14" height="14" fill={color} />
            <text x={px(d.depotLon) + 10} y={py(d.depotLat) - 8} fontSize="11" fontWeight="bold">{d.depotName}</text>
            {d.stops.map((s) => (
              <g key={s.seqNo}>
                <circle cx={px(s.lon)} cy={py(s.lat)} r="9" fill={color} />
                <text x={px(s.lon)} y={py(s.lat) + 4} fontSize="11" fill="#fff" textAnchor="middle">{s.seqNo}</text>
              </g>
            ))}
          </g>
        );
      })}
    </svg>
  );
}
