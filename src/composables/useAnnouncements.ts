import { computed, ref } from 'vue';
import { fetchAnnouncements, fetchUnreadCount, markAnnouncementRead, type AnnouncementItem } from '../api/announcement';

export type Announcement = AnnouncementItem;

const announcements = ref<Announcement[]>([]);
const drafts = ref<Announcement[]>([]);
const unreadCount = ref(0);
const loading = ref(false);

export function useAnnouncements() {
  const loadAnnouncements = async (params?: { keyword?: string; type?: string; onlyUnread?: boolean; page?: number; pageSize?: number }) => {
    loading.value = true;
    try {
      const data = await fetchAnnouncements(params);
      announcements.value = data.list.map(item => ({ ...item, id: String(item.id) } as Announcement));
      unreadCount.value = data.unreadCount;
    } finally {
      loading.value = false;
    }
  };

  const refreshUnreadCount = async () => {
    unreadCount.value = await fetchUnreadCount();
  };

  const openAnnouncement = async (id: string | number) => {
    await markAnnouncementRead(Number(id));
    const target = announcements.value.find(item => String(item.id) === String(id));
    if (target) target.isRead = true;
    unreadCount.value = Math.max(0, unreadCount.value - 1);
  };

  const addAnnouncement = (a: Announcement) => {
    announcements.value.unshift(a);
  };

  const updateAnnouncement = (a: Announcement) => {
    const idx = announcements.value.findIndex(item => String(item.id) === String(a.id));
    if (idx !== -1) announcements.value[idx] = a;
  };

  const deleteAnnouncement = (id: string) => {
    announcements.value = announcements.value.filter(a => String(a.id) !== String(id));
  };

  const addDraft = (a: Announcement) => {
    drafts.value.unshift(a);
  };

  const deleteDraft = (id: string) => {
    drafts.value = drafts.value.filter(d => String(d.id) !== String(id));
  };

  const unreadAnnouncements = computed(() => announcements.value.filter(item => !item.isRead));

  return {
    announcements,
    drafts,
    unreadCount,
    unreadAnnouncements,
    loading,
    loadAnnouncements,
    refreshUnreadCount,
    openAnnouncement,
    addAnnouncement,
    updateAnnouncement,
    deleteAnnouncement,
    addDraft,
    deleteDraft
  };
}
