import api from './http';
import type { ApiResponse, PageResponse } from './types';

export interface MonthlyReportItem {
  id: number;
  driverId: number;
  driverName?: string;
  employeeId?: string;
  reportMonth: string;
  reportTitle: string;
  avgSessionScore?: string;
  totalViolations?: number;
  reportMarkdown?: string;
  pdfUrl?: string;
  readStatus?: number;
  readTime?: string;
}

export async function fetchMonthlyReports(params?: { driverId?: number; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<PageResponse<MonthlyReportItem>>>('/api/admin/monthly-reports', { params });
  return data.data;
}

export async function fetchMonthlyReportDetail(id: number) {
  const { data } = await api.get<ApiResponse<MonthlyReportItem>>(`/api/admin/monthly-reports/${id}`);
  return data.data;
}

export async function publishCurrentMonthReports(modelName?: string) {
  const { data } = await api.post<ApiResponse<{ count: number }>>(
    '/api/admin/monthly-reports/publish-current-month',
    undefined,
    { params: { modelName }, timeout: 600000 }
  );
  return data.data;
}

export async function publishSingleReport(driverId: number, reportMonth: string, modelName?: string) {
  const { data } = await api.post<ApiResponse<string>>(
    '/api/admin/monthly-reports/publish-single',
    undefined,
    { params: { driverId, reportMonth, modelName }, timeout: 180000 }
  );
  if (data.code !== 200) throw new Error(data.message || '月报发布失败');
  return data.data;
}

export async function fetchAllDriversForPublish() {
  const { data } = await api.get<ApiResponse<PageResponse<any>>>('/api/admin/drivers', { params: { pageSize: 100 } });
  return data.data.list;
}
