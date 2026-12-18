const BASE = '/api';

// токен у sessionStorage
let token = sessionStorage.getItem('token');

export function setToken(newToken) {
  token = newToken;
  if (newToken) sessionStorage.setItem('token', newToken);
  else sessionStorage.removeItem('token');
}

async function request(path, method = 'GET', body = undefined) {
  const headers = {};
  if (token) headers['Authorization'] = 'Bearer ' + token;

  let payload = undefined;
  if (body instanceof FormData) {
    payload = body;                                 
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  const res = await fetch(BASE + path, { method, headers, body: payload });

  if (res.status === 401 && path !== '/auth/login') {
    // токен недійсний
    setToken(null);
    sessionStorage.removeItem('user');
    window.location.href = '/login';
    throw new Error('Сесію завершено, увійдіть знову');
  }
  if (!res.ok) {
    let message = res.statusText;
    try {
      const data = await res.json();
      message = data.message || data.error || message;
    } catch (e) {
     
    }
    if (res.status === 403) message = 'Недостатньо прав для цієї дії';
    throw new Error(message);
  }
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

export const api = {
  get: (path) => request(path),
  post: (path, body) => request(path, 'POST', body ?? {}),
  put: (path, body) => request(path, 'PUT', body ?? {}),
  del: (path) => request(path, 'DELETE'),
};
