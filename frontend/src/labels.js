export const STATUS = {
  NEW: 'Новий', REJECTED: 'Відхилено',
  VALIDATED: 'Прийнято', QUARANTINE: 'Карантин',
  PROPOSED: 'Запропоновано', CONFIRMED: 'Підтверджено', IN_TRANSIT: 'У дорозі',
  DELIVERED: 'Доставлено', PARTIAL: 'Частково доставлено', CANCELLED: 'Скасовано',
};

export const ROLE = {
  ADMIN: 'Адміністратор', USER: 'Користувач підрозділу', OPERATOR: 'Оператор даних',
  PLANNER: 'Планувальник', LOGIST: 'Логіст', ANALYST: 'Аналітик',
};

// початкова сторінка для ролі
export function homeFor(role) {
  switch (role) {
    case 'PLANNER': case 'ANALYST': return '/dashboard';
    case 'USER': return '/requests';
    case 'OPERATOR': return '/reports';
    case 'LOGIST': return '/deliveries';
    case 'ADMIN': return '/users';
    default: return '/login';
  }
}

export const fmt = (x, digits = 1) => (x === null || x === undefined ? '—' : Number(x).toFixed(digits));
