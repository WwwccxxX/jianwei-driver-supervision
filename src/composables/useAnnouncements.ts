import { computed, ref } from 'vue';
import {
  createAnnouncement as createAnnouncementRequest,
  createNotification as createNotificationRequest,
  deleteAnnouncement as deleteAnnouncementRequest,
  deleteNotification as deleteNotificationRequest,
  fetchAnnouncements,
  fetchManageableAnnouncements,
  fetchNotifications,
  markAnnouncementRead as markAnnouncementReadRequest,
  fetchUnreadCount,
  markAllNotificationsRead,
  markNotificationRead,
  updateAnnouncement as updateAnnouncementRequest,
  updateNotification as updateNotificationRequest,
  type AnnouncementItem,
  type AnnouncementSavePayload,
} from '../api/announcement';

export type Announcement = AnnouncementItem;

const announcements = ref<Announcement[]>([]);
const notifications = ref<Announcement[]>([]);
const unreadCount = ref(0);
const loading = ref(false);

const normalizeItem = (item: AnnouncementItem) => ({ ...item, id: Number(item.id) } as Announcement);

const ensureListData = (data: any) => ({
  list: Array.isArray(data?.list) ? data.list : [],
  unreadCount: typeof data?.unreadCount === 'number' ? data.unreadCount : 0,
  page: typeof data?.page === 'number' ? data.page : 1,
  pageSize: typeof data?.pageSize === 'number' ? data.pageSize : 20,
  total: typeof data?.total === 'number' ? data.total : 0,
});

export function useAnnouncements() {
  const loadAnnouncements = async (params?: { keyword?: string; type?: string; page?: number; pageSize?: number; status?: number; manageMode?: boolean }) => {
    loading.value = true;
    try {
      const data = ensureListData(params?.manageMode
        ? await fetchManageableAnnouncements({ keyword: params.keyword, type: params.type, status: params.status, page: params.page, pageSize: params.pageSize })
        : await fetchAnnouncements(params));
      announcements.value = data.list.map(normalizeItem);
    } finally {
      loading.value = false;
    }
  };

  const openAnnouncement = async (id: string | number) => {
    await markAnnouncementReadRequest(Number(id));
    const updateItem = (item: Announcement) => {
      if (String(item.id) !== String(id)) return item;
      return {
        ...item,
        isRead: true,
        readCount: (item.readCount ?? 0) + (item.isRead ? 0 : 1),
      };
    };
    announcements.value = announcements.value.map(updateItem);
  };

  const loadNotifications = async (params?: { keyword?: string; type?: string; onlyUnread?: boolean; page?: number; pageSize?: number }) => {
    loading.value = true;
    try {
      const data = ensureListData(await fetchNotifications(params));
      notifications.value = data.list.map(normalizeItem);
      unreadCount.value = data.unreadCount;
    } finally {
      loading.value = false;
    }
  };

  const refreshUnreadCount = async () => {
    unreadCount.value = await fetchUnreadCount();
  };

  const openNotification = async (id: string | number) => {
    await markNotificationRead(Number(id));
    const target = notifications.value.find(item => String(item.id) === String(id));
    if (target && !target.isRead) {
      target.isRead = true;
      unreadCount.value = Math.max(0, unreadCount.value - 1);
    }
  };

  const markAllRead = async () => {
    await markAllNotificationsRead();
    notifications.value = notifications.value.map(item => ({ ...item, isRead: true }));
    unreadCount.value = 0;
  };

  const saveAnnouncement = async (payload: AnnouncementSavePayload, id?: number) => {
    if (id) {
      await updateAnnouncementRequest(id, payload);
    } else {
      await createAnnouncementRequest(payload);
    }
    await loadAnnouncements({ page: 1, pageSize: 100 });
  };

  const removeAnnouncement = async (id: string | number) => {
    await deleteAnnouncementRequest(Number(id));
    announcements.value = announcements.value.filter(a => String(a.id) !== String(id));
  };

  const saveNotification = async (payload: AnnouncementSavePayload, id?: number) => {
    if (id) {
      await updateNotificationRequest(id, payload);
    } else {
      await createNotificationRequest(payload);
    }
  };

  const removeNotification = async (id: string | number) => {
    await deleteNotificationRequest(Number(id));
    notifications.value = notifications.value.filter(item => String(item.id) !== String(id));
  };

  const unreadNotifications = computed(() => notifications.value.filter(item => !item.isRead));
  const readNotifications = computed(() => notifications.value.filter(item => item.isRead));

  return {
    announcements,
    notifications,
    unreadCount,
    unreadNotifications,
    readNotifications,
    loading,
    loadAnnouncements,
    loadNotifications,
    refreshUnreadCount,
    openAnnouncement,
    openNotification,
    markAllRead,
    saveAnnouncement,
    removeAnnouncement,
    saveNotification,
    removeNotification,
  };
}
