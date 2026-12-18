import { Navigate, NavLink, Outlet, Route, Routes, useNavigate } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import { ROLE, homeFor } from './labels.js';
import Login from './pages/Login.jsx';
import Dashboard from './pages/Dashboard.jsx';
import Insights from './pages/Insights.jsx';
import RoutePlanner from './pages/RoutePlanner.jsx';
import Deliveries from './pages/Deliveries.jsx';
import Stock from './pages/Stock.jsx';
import Reports from './pages/Reports.jsx';
import Requests from './pages/Requests.jsx';
import Users from './pages/Users.jsx';
import Audit from './pages/Audit.jsx';


const MENU = [
  { to: '/dashboard', text: 'Прогноз і дефіцит', roles: ['PLANNER', 'ANALYST'] },
  { to: '/insights', text: 'Аналітика', roles: ['PLANNER', 'ANALYST'] },
  { to: '/routes', text: 'Планування маршрутів', roles: ['PLANNER'] },
  { to: '/deliveries', text: 'Доставки', roles: ['PLANNER', 'LOGIST', 'ANALYST'] },
  { to: '/stock', text: 'Запаси', roles: ['USER', 'OPERATOR', 'PLANNER', 'ANALYST', 'LOGIST'] },
  { to: '/reports', text: 'Звіти', roles: ['USER', 'OPERATOR', 'PLANNER'] },
  { to: '/requests', text: 'Запити на МТЗ', roles: ['USER', 'PLANNER'] },
  { to: '/users', text: 'Користувачі', roles: ['ADMIN'] },
  { to: '/audit', text: 'Журнал аудиту', roles: ['ADMIN'] },
];

function Guard({ roles, children }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />;
  return children;
}

function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  return (
    <div>
      <header className="topbar">
        <div className="brand">Логістична система</div>
        <nav>
          {MENU.filter((m) => m.roles.includes(user.role)).map((m) => (
            <NavLink key={m.to} to={m.to} className={({ isActive }) => (isActive ? 'active' : '')}>
              {m.text}
            </NavLink>
          ))}
        </nav>
        <div className="user">
          <span>{user.fullName} ({ROLE[user.role]})</span>
          <button className="small" onClick={() => { logout(); navigate('/login'); }}>Вийти</button>
        </div>
      </header>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}

function Home() {
  const { user } = useAuth();
  return <Navigate to={user ? homeFor(user.role) : '/login'} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route element={<Guard><Layout /></Guard>}>
        <Route path="/dashboard" element={<Guard roles={['PLANNER', 'ANALYST']}><Dashboard /></Guard>} />
        <Route path="/insights" element={<Guard roles={['PLANNER', 'ANALYST']}><Insights /></Guard>} />
        <Route path="/routes" element={<Guard roles={['PLANNER']}><RoutePlanner /></Guard>} />
        <Route path="/deliveries" element={<Guard roles={['PLANNER', 'LOGIST', 'ANALYST']}><Deliveries /></Guard>} />
        <Route path="/stock" element={<Guard roles={['USER', 'OPERATOR', 'PLANNER', 'ANALYST', 'LOGIST']}><Stock /></Guard>} />
        <Route path="/reports" element={<Guard roles={['USER', 'OPERATOR', 'PLANNER']}><Reports /></Guard>} />
        <Route path="/requests" element={<Guard roles={['USER', 'PLANNER']}><Requests /></Guard>} />
        <Route path="/users" element={<Guard roles={['ADMIN']}><Users /></Guard>} />
        <Route path="/audit" element={<Guard roles={['ADMIN']}><Audit /></Guard>} />
      </Route>
      <Route path="*" element={<Home />} />
    </Routes>
  );
}
