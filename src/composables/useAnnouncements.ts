import { ref } from 'vue';

export interface Announcement {
  id: string;
  title: string;
  content: string;
  type: 'notice' | 'alert' | 'policy' | 'assessment' | 'internal';
  author: string;
  date: string;
  isPinned: boolean;
  readCount: number;
  isRead?: boolean;
}

const announcements = ref<Announcement[]>([
  {
    id: '1',
    title: '智慧物流系统 3.0 版本正式上线通知',
    content: '本次更新包含全新的视觉导航引擎、更智能的驾驶指纹识别以及全方位的安全闭环管理。请各终端负责人及时更新系统，确保运营平稳运行。包含多项性能优化及安全加固方案，提升整体系统响应速度。',
    type: 'notice',
    author: '系统管理员',
    date: '2026-04-21',
    isPinned: true,
    readCount: 1240,
    isRead: false
  },
  {
    id: '3',
    title: '关于开展“驾驶标杆”评选活动的通知',
    content: '为鼓励安全文明驾驶，本月将根据系统综合得分评选出前 5% 的驾驶员作为月度标杆，并给予相应的绩效奖励。具体的评分维度请参考“安全指数说明书”。',
    type: 'assessment',
    author: '运营中心',
    date: '2026-04-18',
    isPinned: false,
    readCount: 522,
    isRead: true
  },
  {
    id: '4',
    title: '道路交通运输安全法律法规宣贯公告',
    content: '根据国家最新发布的《道路运输安全管理条例》，请各单位集中组织驾驶员进行线上法律实操考核。重点关注危化品运输、长途客运等高风险领域的合规操作标准。',
    type: 'policy',
    author: '合规办公室',
    date: '2026-04-15',
    isPinned: false,
    readCount: 311,
    isRead: true
  }
]);

const drafts = ref<Announcement[]>([]);

export function useAnnouncements() {
  const addAnnouncement = (a: Announcement) => {
    announcements.value.unshift(a);
  };

  const updateAnnouncement = (a: Announcement) => {
    const idx = announcements.value.findIndex(item => item.id === a.id);
    if (idx !== -1) {
      announcements.value[idx] = a;
    }
  };

  const deleteAnnouncement = (id: string) => {
    announcements.value = announcements.value.filter(a => a.id !== id);
  };

  const addDraft = (a: Announcement) => {
    drafts.value.unshift(a);
  };

  const deleteDraft = (id: string) => {
    drafts.value = drafts.value.filter(d => d.id !== id);
  };

  return {
    announcements,
    drafts,
    addAnnouncement,
    updateAnnouncement,
    deleteAnnouncement,
    addDraft,
    deleteDraft
  };
}
