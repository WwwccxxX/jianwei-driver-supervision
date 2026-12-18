import api from './http';
import type { ApiResponse, SecurityReportOverviewData } from './types';

export interface FleetReportGenerateRequest {
  modelName?: string;
  rangeType?: 'day' | 'week' | 'month' | 'year';
}

export interface FleetReportData {
  id: number;
  adminUserId: number;
  reportDate: string;
  rangeType?: 'day' | 'week' | 'month' | 'year';
  modelName: string;
  reportTitle: string;
  riskLevel: string;
  reportScore: string;
  totalDrivers: number;
  totalViolations: number;
  reportMarkdown?: string;
  pdfUrl?: string;
}

export async function fetchSecurityReportOverview() {
  const { data } = await api.get<ApiResponse<SecurityReportOverviewData>>('/api/security-reports/overview');
  return data.data;
}

export async function fetchLatestFleetReport(rangeType?: 'day' | 'week' | 'month' | 'year') {
  const { data } = await api.get<ApiResponse<FleetReportData | null>>('/api/security-reports/fleet/latest', { params: { rangeType } });
  return data.data;
}

export async function regenerateFleetReport(payload: FleetReportGenerateRequest) {
  const { data } = await api.post<ApiResponse<FleetReportData>>('/api/security-reports/fleet/regenerate', payload);
  return data.data;
}
