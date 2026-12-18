import api from './http';
import type { ApiResponse } from './types';

export interface AnnouncementItem {
  id: number;
  title: string;
  content: string;
  type: 'notice' | 'alert' | 'policy' | 'assessment' | 'internal';
  author: string;
  date: string;
  isPinned: boolean;
  readCount?: number;
  isRead?: boolean;
  publisherId?: number;
}

export interface AnnouncementListData {
  list: AnnouncementItem[];
  unreadCount: number;
  page: number;
  pageSize: number;
  total: number;
}

export interface AnnouncementSavePayload {
  title: string;
  content: string;
  type: AnnouncementItem['type'];
  authorName: string;
  pinned?: boolean;
  status?: number;
  publisherId?: number;
}

export async function fetchAnnouncements(params?: { keyword?: string; type?: string; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<AnnouncementListData>>('/api/announcements', { params });
  return data.data;
}

export async function fetchManageableAnnouncements(params?: { keyword?: string; type?: string; status?: number; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<AnnouncementListData>>('/api/admin/announcements', { params });
  return data.data;
}

export async function markAnnouncementRead(id: number) {
  await api.post(`/api/announcements/${id}/read`);
}

export async function fetchNotifications(params?: { keyword?: string; type?: string; onlyUnread?: boolean; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<AnnouncementListData>>('/api/notifications', { params });
  return data.data;
}

export async function markNotificationRead(id: number) {
  await api.post(`/api/notifications/${id}/read`);
}

export async function markAllNotificationsRead() {
  await api.post('/api/notifications/read-all');
}

export async function fetchUnreadCount() {
  const { data } = await api.get<ApiResponse<{ unreadCount: number }>>('/api/notifications/unread-count');
  return data.data.unreadCount;
}

export async function createAnnouncement(payload: AnnouncementSavePayload) {
  const { data } = await api.post<ApiResponse<{ id: number }>>('/api/admin/announcements', payload);
  return data.data;
}

export async function updateAnnouncement(id: number, payload: AnnouncementSavePayload) {
  await api.put(`/api/admin/announcements/${id}`, payload);
}

export async function deleteAnnouncement(id: number) {
  await api.delete(`/api/admin/announcements/${id}`);
}

export async function createNotification(payload: AnnouncementSavePayload) {
  const { data } = await api.post<ApiResponse<{ id: number }>>('/api/admin/notifications', payload);
  return data.data;
}

export async function updateNotification(id: number, payload: AnnouncementSavePayload) {
  await api.put(`/api/admin/notifications/${id}`, payload);
}

export async function deleteNotification(id: number) {
  await api.delete(`/api/admin/notifications/${id}`);
}
