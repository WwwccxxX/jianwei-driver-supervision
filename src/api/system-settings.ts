import api from './http';
import type { ApiResponse, SystemSettingsData } from './types';

export async function fetchSystemSettings() {
  const { data } = await api.get<ApiResponse<SystemSettingsData>>('/api/admin/system-settings');
  return data.data;
}

export async function saveSystemSettings(payload: SystemSettingsData) {
  await api.put('/api/admin/system-settings', payload);
}
