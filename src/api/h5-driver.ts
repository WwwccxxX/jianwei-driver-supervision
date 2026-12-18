import api from './http';
import { changePassword, login, logout } from './auth';

type ApiResponse<T> = {
  code: number;
  message: string;
  data: T;
};

type PageResult<T> = {
  list?: T[];
  records?: T[];
  total?: number;
};

async function unwrap<T>(promise: Promise<{ data: ApiResponse<T> }>) {
  const { data } = await promise;
  if (data.code !== 200) {
    throw new Error(data.message || '请求失败');
  }
  return data.data;
}

export type DriverHomeData = {
  driverName: string;
  vehiclePlate: string;
  safetyScore: number | string;
  todayDriveMinutes: number;
  todayTripCount: number;
  currentTripStatus: string;
  newsSummary?: string;
  newsList?: { id: string; title: string; source?: string; time?: string }[];
  unreadAnnouncementCount?: number;
  announcementList?: AnnouncementItem[];
};

export type AnnouncementItem = {
  id: number | string;
  title: string;
  content: string;
  publishTime?: string;
  date?: string;
  isRead?: boolean;
  unread?: boolean;
};

export type TripItem = {
  id: string;
  startTime: string;
  endTime: string;
  status: string;
  durationText: string;
  score: number | string;
  violations: number;
  canPlayback: boolean;
  videoUrl?: string;
  playbackUrl?: string;
  logs?: { id?: string; time?: string; msg?: string; type?: string; startOffsetSeconds?: number | null }[];
};

export type ViolationItem = {
  id: string | number;
  type: string;
  level: string;
  time?: string;
  endTime?: string;
  tripId?: string;
  evidence?: string;
  thumbnail?: string;
  attachments?: { name: string; url: string }[];
  videoUrl?: string;
  videoStartTime?: string;
  videoEndTime?: string;
  clipStartOffsetSeconds?: number;
  clipEndOffsetSeconds?: number;
  status?: string;
  appealReason?: string;
};

export type ViolationClipExportData = {
  violationId: number;
  clipUrl: string;
  fileName: string;
  clipDurationSeconds: number;
};

export type MonthlyReportItem = {
  id: number | string;
  reportMonth: string;
  reportTitle: string;
  avgSessionScore?: string;
  readStatus?: number;
  reportMarkdown?: string;
  pdfUrl?: string;
};

export type DriverProfile = {
  name: string;
  vehiclePlate: string;
  gender?: string;
  age?: number;
  totalTrips: number;
  totalViolations: number;
  safetyProfileStatus: string;
  licenseType?: string;
  lastLogin?: string;
  phone?: string;
  email?: string;
  address?: string;
  avatar?: string;
  avatarUrl?: string;
  docs?: { name: string; uploaded: boolean; fileUrl?: string }[];
  documents?: { name: string; uploaded: boolean; fileUrl?: string }[];
};

export async function driverLogin(payload: { account: string; password: string }) {
  return login(payload);
}

export async function driverLogout() {
  return logout();
}

export async function fetchDriverHome() {
  return unwrap(api.get<ApiResponse<DriverHomeData>>('/api/driver/home'));
}

export async function fetchAnnouncements() {
  return unwrap(api.get<ApiResponse<PageResult<AnnouncementItem>>>('/api/announcements'));
}

export async function readAnnouncement(id: string | number) {
  return unwrap(api.post<ApiResponse<null>>(`/api/announcements/${id}/read`));
}

export async function fetchTrips(params?: { date?: string; risk?: string }) {
  return unwrap(api.get<ApiResponse<{ activeTrip: { id: string; startTime: string } | null; history: TripItem[] }>>('/api/driver/trips', { params }));
}

export async function fetchViolations(params?: Record<string, string>) {
  return unwrap(api.get<ApiResponse<PageResult<ViolationItem>>>('/api/driver/violations', { params }));
}

function normalizeViolationId(id: string | number) {
  return typeof id === 'string' ? id.replace(/^VIO-/, '') : id;
}

export async function submitViolationAppeal(id: string | number, payload: { reason: string }) {
  return unwrap(api.post<ApiResponse<null>>(`/api/driver/violations/${normalizeViolationId(id)}/appeal`, payload));
}

export async function fetchViolationPlayback(id: string | number) {
  return unwrap(api.get<ApiResponse<ViolationItem>>(`/api/driver/violations/${normalizeViolationId(id)}/playback`));
}

export async function exportViolationClip(id: string | number) {
  return unwrap(api.post<ApiResponse<ViolationClipExportData>>(`/api/driver/violations/${normalizeViolationId(id)}/clip-export`));
}

export async function fetchReportOverview() {
  return unwrap(api.get<ApiResponse<Record<string, unknown>>>('/api/security-reports/overview'));
}

export async function fetchMonthlyReports() {
  return unwrap(api.get<ApiResponse<PageResult<MonthlyReportItem>>>('/api/driver/monthly-reports'));
}

export async function fetchMonthlyReportDetail(id: string | number) {
  return unwrap(api.get<ApiResponse<MonthlyReportItem>>(`/api/driver/monthly-reports/${id}`));
}

export async function fetchDriverProfile() {
  return unwrap(api.get<ApiResponse<DriverProfile>>('/api/driver/profile'));
}

export async function updateDriverProfile(payload: { realName: string; phone?: string; email?: string; address?: string }) {
  return unwrap(api.post<ApiResponse<null>>('/api/driver/profile', payload));
}

export async function updateDriverPassword(payload: { oldPassword: string; newPassword: string }) {
  return changePassword(payload);
}

export async function uploadDriverAvatar(file: File) {
  const form = new FormData();
  form.append('file', file);
  const { data } = await api.post<ApiResponse<{ avatarUrl: string }>>('/api/driver/profile/avatar/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  if (data.code !== 200) {
    throw new Error(data.message || '头像上传失败');
  }
  return data.data.avatarUrl;
}

export async function uploadDriverDocument(docName: string, file: File) {
  const form = new FormData();
  form.append('docName', docName);
  form.append('file', file);
  const { data } = await api.post<ApiResponse<{ name: string; uploaded: boolean; fileUrl?: string }[]>>('/api/driver/profile/documents/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  if (data.code !== 200) {
    throw new Error(data.message || '上传失败');
  }
  return data.data;
}
