import api from './http';
import type { ApiResponse, PageResponse, ViolationClipExportData, ViolationManageItem, ViolationPlaybackData, ViolationStatsData } from './types';

export async function fetchDriverViolationPlayback(id: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.get<ApiResponse<ViolationPlaybackData>>(`/api/driver/violations/${rawId}/playback`);
  return data.data;
}

export async function fetchViolationList(params?: { keyword?: string; type?: string; level?: string; date?: string; scope?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<ViolationManageItem>>>('/api/admin/violations', { params });
  return data.data;
}

export async function fetchViolationStats() {
  const { data } = await api.get<ApiResponse<ViolationStatsData>>('/api/admin/violations/stats');
  return data.data;
}

export async function fetchViolationPlayback(id: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.get<ApiResponse<ViolationPlaybackData>>(`/api/admin/violations/${rawId}/playback`);
  return data.data;
}

export async function exportViolationClip(id: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.post<ApiResponse<ViolationClipExportData>>(`/api/admin/violations/${rawId}/clip-export`);
  return data.data;
}

export async function createViolation(payload: { tripId: string; violationType: number; violationDesc: string; dangerLevel: number; startTime: string; endTime?: string; durationSeconds?: number; confidence?: number }) {
  const { data } = await api.post<ApiResponse<null>>('/api/admin/violations', payload);
  return data.data;
}

export async function deleteViolation(id: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.delete<ApiResponse<null>>(`/api/admin/violations/${rawId}`);
  if (data.code !== 200) throw new Error(data.message || '删除违规记录失败');
  return data.data;
}

export async function submitViolationAppeal(id: string, reason: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.post<ApiResponse<null>>(`/api/driver/violations/${rawId}/appeal`, { reason });
  if (data.code !== 200) throw new Error(data.message || '申诉提交失败');
  return data.data;
}

export async function reviewViolationAppeal(appealId: number, status: 1 | 2, reason?: string) {
  if (!Number.isSafeInteger(appealId) || appealId <= 0) throw new Error('申诉编号无效，请刷新列表');
  const { data } = await api.post<ApiResponse<null>>(`/api/admin/violations/${appealId}/appeal/review`, { status, reason });
  if (data.code !== 200) throw new Error(data.message || '申诉审核失败');
  return data.data;
}
