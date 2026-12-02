const BASE = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

export class ApiError extends Error {
  constructor(message, status, kind) {
    super(message);
    this.status = status;
    this.kind = kind;
  }
}

export function uuid() {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) return crypto.randomUUID();
  return 'id-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10);
}

export function anonUserId() {
  try {
    let id = localStorage.getItem('anonUserId');
    if (!id) {
      id = uuid();
      localStorage.setItem('anonUserId', id);
    }
    return id;
  } catch {
    return 'anonymous';
  }
}

async function request(path, { method = 'GET', body, timeoutMs = 30000 } = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  let response;
  try {
    response = await fetch(`${BASE}${path}`, {
      method,
      headers: { 'Content-Type': 'application/json', 'X-Anon-User-Id': anonUserId() },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal,
    });
  } catch (err) {
    if (err.name === 'AbortError') {
      throw new ApiError('The server took too long to respond. Please try again.', 0, 'timeout');
    }
    throw new ApiError('Cannot reach the server. Check your internet connection and try again.', 0, 'network');
  } finally {
    clearTimeout(timer);
  }

  let data = null;
  try {
    data = await response.json();
  } catch {
  }
  if (!response.ok) {
    throw new ApiError(data?.message || data?.detail || `Request failed (${response.status}).`, response.status, 'http');
  }
  return data;
}

export const api = {
  topics: () => request('/topics'),
  listSessions: () => request('/sessions'),
  createSession: (payload) => request('/sessions', { method: 'POST', body: payload }),
  getSession: (id) => request(`/sessions/${id}`),
  submitAnswer: (id, payload) => request(`/sessions/${id}/answers`, { method: 'POST', body: payload }),
  endSession: (id) => request(`/sessions/${id}/end`, { method: 'POST' }),
  evaluate: (id) => request(`/sessions/${id}/evaluate`, { method: 'POST', timeoutMs: 240000 }),
  getReport: (id) => request(`/sessions/${id}/report`),
};
