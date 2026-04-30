import api from './http';
import type { ApiResponse, PageResponse } from './types';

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
  status: 'active' | 'suspended' | 'on-leave';
  isOnline: boolean;
  vehiclePlate: string;
  score: number;
  safetyRating: number;
  tags: string[];
  password: string;
  licenseType: string;
  lastMedicalCheck: string;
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

export async function deleteDriver(id: number) {
  await api.delete(`/api/admin/drivers/${id}`);
}
