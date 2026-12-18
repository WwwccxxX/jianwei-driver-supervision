import axios from 'axios';

const api = axios.create({
  timeout: 15000,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('jw_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl = String(error?.config?.url || '');
    const isLoginRequest = requestUrl.includes('/api/auth/login');
    const isH5Route = window.location.pathname.startsWith('/h5');

    if (status === 401 && !isLoginRequest) {
      localStorage.removeItem('jw_token');
      localStorage.removeItem('jw_user');
      const target = isH5Route ? '/h5/login' : '/login';
      if (window.location.pathname !== target) {
        window.location.href = target;
      }
    }
    return Promise.reject(error);
  }
);

export default api;
