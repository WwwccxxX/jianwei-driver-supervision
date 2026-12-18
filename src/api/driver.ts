import api from './http';
import type { ApiResponse, PageResponse, ViolationClipExportData } from './types';

export interface DriverViolation {
  id: string;
  time: string;
  type: string;
  riskLevel: '高风险' | '中风险' | '低风险';
}

export interface DriverDocument {
  name: string;
  uploaded: boolean;
  fileUrl?: string;
}

export interface DriverProfile {
  id: number;
  name: string;
  employeeId: string;
  avatar: string;
  phone: string;
  email: string;
  entryDate: string;
  isOnline: boolean;
  enabled: boolean;
  vehiclePlate: string;
  tags: string[];
  password: string;
  licenseType: string;
  lastLogin: string;
  totalTrips: number;
  totalViolations: number;
  gender: string;
  age: number;
  address: string;
  safetyProfileStatus: 'ready' | 'processing';
  violations: DriverViolation[];
  docs: DriverDocument[];
  monthlyReports: string[];
}

export interface DriverHomeData {
  profile: {
    name: string;
    employeeId: string;
    vehiclePlate: string;
  };
  todayTrips: number;
  weeklyTrips: number;
  weeklyScore: number;
}

export async function fetchDrivers(params?: { keyword?: string; licenseType?: string; status?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<DriverProfile>>>('/api/admin/drivers', { params });
  return data.data;
}

export async function fetchDriverDetail(id: number) {
  const { data } = await api.get<ApiResponse<DriverProfile>>(`/api/admin/drivers/${id}`);
  return data.data;
}

export async function createDriver(payload: Record<string, any>) {
  const { data } = await api.post<ApiResponse<{ id: number }>>('/api/admin/drivers', payload);
  return data.data;
}

export async function updateDriver(id: number, payload: Record<string, any>) {
  await api.put(`/api/admin/drivers/${id}`, payload);
}

export async function updateDriverStatus(id: number, enabled: boolean) {
  const { data } = await api.patch<ApiResponse<null>>(`/api/admin/drivers/${id}/status`, { enabled });
  if (data.code !== 200) throw new Error(data.message || '账号状态更新失败');
}

export async function deleteDriver(id: number) {
  await api.delete(`/api/admin/drivers/${id}`);
}

export async function fetchDriverMyViolations(params?: { keyword?: string; type?: string; level?: string; date?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<any>>>('/api/driver/violations', { params });
  return data.data;
}

export async function exportDriverViolationClip(id: string) {
  const rawId = Number(id.replace('VIO-', ''));
  const { data } = await api.post<ApiResponse<ViolationClipExportData>>(`/api/driver/violations/${rawId}/clip-export`);
  return data.data;
}

export async function fetchDriverMyReports(params?: { page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<any>>>('/api/driver/monthly-reports', { params });
  return data.data;
}

export async function markDriverReportRead(reportId: number) {
  await api.post(`/api/driver/monthly-reports/${reportId}/read`);
}

export async function fetchDriverProfile() {
  const { data } = await api.get<ApiResponse<DriverProfile>>('/api/driver/profile');
  return data.data;
}

export async function fetchDriverHome() {
  const { data } = await api.get<ApiResponse<DriverHomeData>>('/api/driver/home');
  return data.data;
}

export async function fetchDriverTrips(params?: { date?: string; risk?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<any>>('/api/driver/trips', { params });
  return data.data;
}

export async function fetchAdminHistoryPlayback(params?: { date?: string; risk?: string }) {
  const { data } = await api.get<ApiResponse<any[]>>('/api/admin/history-playback', { params });
  return data.data;
}

export async function fetchAdminHistoryPlaybackDetail(sessionId: string | number) {
  const rawId = String(sessionId).replace('TRIP-', '');
  const { data } = await api.get<ApiResponse<any>>(`/api/admin/history-playback/${rawId}`);
  return data.data;
}
