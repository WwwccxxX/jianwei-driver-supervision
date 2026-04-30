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
  readCount: number;
  isRead?: boolean;
}

export interface AnnouncementListData {
  list: AnnouncementItem[];
  unreadCount: number;
  page: number;
  pageSize: number;
  total: number;
}

export async function fetchAnnouncements(params?: { keyword?: string; type?: string; onlyUnread?: boolean; page?: number; pageSize?: number }) {
  const { data } = await api.get<ApiResponse<AnnouncementListData>>('/api/notifications', { params });
  return data.data;
}

export async function markAnnouncementRead(id: number) {
  await api.post(`/api/notifications/${id}/read`);
}

export async function fetchUnreadCount() {
  const { data } = await api.get<ApiResponse<{ unreadCount: number }>>('/api/notifications/unread-count');
  return data.data.unreadCount;
}
