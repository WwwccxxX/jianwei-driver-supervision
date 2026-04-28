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
    id: 'sys-001',
    title: '今日驾驶前核验已完成，请确认班次信息',
    content: '系统已为您完成今日驾驶资质、车辆状态与排班匹配校验。当前班次开始时间为 08:30，请提前 10 分钟进入待命状态，如需调整请联系调度中心。',
    type: 'notice',
    author: '调度中心',
    date: '2026-04-29 07:40',
    isPinned: true,
    readCount: 86,
    isRead: false
  },
  {
    id: 'sys-002',
    title: '检测到昨日存在 1 条待确认违规记录',
    content: '系统在昨日行程回放中识别到 1 条待确认违规记录，当前已进入人工复核流程。在最终结果下发前不会计入月度考核，请留意后续系统通知。',
    type: 'alert',
    author: '安全风控引擎',
    date: '2026-04-29 08:10',
    isPinned: true,
    readCount: 64,
    isRead: false
  },
  {
    id: 'sys-003',
    title: '本周安全评分已更新',
    content: '您的本周综合安全评分已更新为 96 分，较上周提升 3 分。提升主要来源于疲劳预警响应及时、急加速次数下降以及车道保持稳定性提升。',
    type: 'assessment',
    author: '安全评估中心',
    date: '2026-04-28 18:20',
    isPinned: false,
    readCount: 112,
    isRead: true
  },
  {
    id: 'sys-004',
    title: '五一节前行车要求已发布',
    content: '节前高峰期间将加强长时驾驶、分心行为与超速行为监测。请重点关注休息时长、夜间驾驶间隔及恶劣天气路段通行要求，避免因连续驾驶导致风险上升。',
    type: 'policy',
    author: '合规办公室',
    date: '2026-04-28 12:00',
    isPinned: false,
    readCount: 203,
    isRead: true
  },
  {
    id: 'sys-005',
    title: '车载终端固件将于今晚自动更新',
    content: '今晚 23:30 至 23:50 将进行车载终端静默升级，升级期间请确保车辆处于熄火待机状态。若设备未在线，系统将在次日首次停车后自动补装更新。',
    type: 'internal',
    author: '设备运维中心',
    date: '2026-04-27 16:45',
    isPinned: false,
    readCount: 157,
    isRead: true
  },
  {
    id: 'sys-006',
    title: '您有 1 条申诉结果已返回',
    content: '您提交的历史违规申诉已完成复核。请进入“违规管理 - 申诉通道”查看处理结论及人工复核说明，如对结果仍有异议，可在 24 小时内再次补充材料。',
    type: 'notice',
    author: '人工复核中心',
    date: '2026-04-27 10:15',
    isPinned: false,
    readCount: 71,
    isRead: false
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
