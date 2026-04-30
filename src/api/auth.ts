import api from './http';
import type { ApiResponse, LoginResponseData, LoginUserInfo } from './types';

export async function login(payload: { email: string; password: string }) {
  const { data } = await api.post<ApiResponse<LoginResponseData>>('/api/auth/login', payload);
  return data.data;
}

export async function getCurrentUser() {
  const { data } = await api.get<ApiResponse<LoginUserInfo>>('/api/auth/me');
  return data.data;
}

export async function logout() {
  await api.post('/api/auth/logout');
}
