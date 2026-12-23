const TOKEN_KEY = 'agri_ticket_token';
const USER_KEY = 'agri_ticket_user';

export class ApiError extends Error {
  constructor(message, status, code) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || '';
}

export function getStoredUser() {
  const value = localStorage.getItem(USER_KEY);
  if (!value) return null;

  try {
    return JSON.parse(value);
  } catch {
    localStorage.removeItem(USER_KEY);
    return null;
  }
}

export function saveSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function saveUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

function handleUnauthorized() {
  clearSession();
  window.dispatchEvent(new Event('auth:unauthorized'));
}

async function request(path, { method = 'GET', body, signal } = {}) {
  const headers = { Accept: 'application/json' };
  const token = getToken();

  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  let response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new ApiError('网络连接失败，请检查后端服务是否启动');
  }

  if (response.status === 401) {
    handleUnauthorized();
    throw new ApiError('登录已过期，请重新登录', 401);
  }

  const text = await response.text();
  let result = null;
  if (text) {
    try {
      result = JSON.parse(text);
    } catch {
      if (!response.ok) {
        throw new ApiError(`请求失败（${response.status}）`, response.status);
      }
      throw new ApiError('后端返回了无法解析的数据', response.status);
    }
  }

  if (!response.ok) {
    throw new ApiError(result?.message || `请求失败（${response.status}）`, response.status);
  }
  if (result && result.code !== undefined && result.code !== 0) {
    throw new ApiError(result.message || '请求失败', response.status, result.code);
  }

  return result?.data;
}

export const authApi = {
  register: (data) => request('/api/auth/register', { method: 'POST', body: data }),
  login: (data) => request('/api/auth/login', { method: 'POST', body: data }),
  me: () => request('/api/auth/me'),
};

export const userApi = {
  technicians: () => request('/api/user/technicians'),
};

export const conversationApi = {
  list: () => request('/api/conversations'),
  create: (title) => request('/api/conversations', { method: 'POST', body: { title } }),
  messages: (conversationId, page = 1, size = 20) => {
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    return request(`/api/conversations/${conversationId}/messages?${params}`);
  },
};

export const ticketApi = {
  list: ({ status = '', page = 1, size = 20 }) => {
    const params = new URLSearchParams({
      status: status === '' ? '' : String(status),
      page: String(page),
      size: String(size),
    });
    return request(`/api/tickets?${params}`);
  },
  detail: (id) => request(`/api/tickets/${id}`),
  confirm: (id, assigneeId) =>
    request(`/api/tickets/${id}/confirm`, { method: 'POST', body: { assigneeId } }),
  transition: (id, toStatus, remark) =>
    request(`/api/tickets/${id}/transition`, {
      method: 'POST',
      body: { toStatus, remark },
    }),
};

export function createChatStreamUrl(conversationId, content, token) {
  const params = new URLSearchParams({
    conversationId: String(conversationId),
    content,
    token,
  });
  return `/api/chat/stream?${params}`;
}
