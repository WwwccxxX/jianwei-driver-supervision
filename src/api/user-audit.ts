import api from './http';
import type { ApiResponse, PageResponse, UserAuditItem } from './types';

export async function fetchUserAuditList(params?: { keyword?: string; company?: string; role?: string; status?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<UserAuditItem>>>('/api/admin/users', { params });
  return data.data;
}

export async function updateUserStatus(id: number, status: number) {
  await api.put(`/api/admin/users/${id}/status`, { status });
}
