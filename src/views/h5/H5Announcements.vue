<template>
  <div class="container">
    <div class="hero-head">
      <div class="hero-title">公告中心</div>
    </div>

    <div class="stats-strip">
      <div class="stat-card"><div class="stat-value">{{ filteredList.length }}</div><div class="stat-label">当前结果</div></div>
      <div class="stat-card"><div class="stat-value">{{ unreadCount }}</div><div class="stat-label">未读公告</div></div>
      <div class="stat-card"><div class="stat-value">{{ typeLabel }}</div><div class="stat-label">筛选类型</div></div>
    </div>

    <div class="filter-bar">
      <select v-model="timeFilter" class="filter-input"><option value="all">全部时间</option><option value="today">今天</option><option value="month">本月</option></select>
      <select v-model="typeFilter" class="filter-input"><option value="all">全部类型</option><option value="安全提醒">安全提醒</option><option value="平台通知">平台通知</option></select>
    </div>

    <div v-if="!filteredList.length" class="empty-card">当前暂无公告内容</div>
    <div v-for="item in filteredList" :key="item.id" class="notice-card" @click="openDetail(item)">
      <div class="notice-top"><div class="notice-title">{{ item.title }}</div><div class="notice-status">{{ item.unread ? '未读' : '已读' }}</div></div>
      <div class="notice-meta">发布时间 {{ item.publishTime }}</div>
      <div class="notice-content">{{ item.content }}</div>
    </div>
    <div v-if="selected" class="modal-mask" @click="closeDetail"></div>
    <div v-if="selected" class="modal-panel">
      <div class="detail-top"><div class="detail-type">{{ selectedType }}</div><button class="close-icon" @click="closeDetail">×</button></div>
      <div class="modal-title">{{ selected.title }}</div>
      <div class="modal-content">{{ selected.content }}</div>
      <div class="detail-bottom"><div class="detail-dept">平台运营中心</div><div class="modal-meta">{{ selected.publishTime }}</div></div>
      <button class="close-btn" @click="closeDetail">关闭</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { fetchAnnouncements, readAnnouncement, type AnnouncementItem } from '@/src/api/h5-driver';
const list = ref<AnnouncementItem[]>([]);
const selected = ref<AnnouncementItem | null>(null);
const timeFilter = ref('all');
const typeFilter = ref('all');
const unreadCount = computed(() => list.value.filter((item) => !item.isRead && item.unread !== false).length);
const typeLabel = computed(() => typeFilter.value === 'all' ? '全部' : typeFilter.value);
const selectedType = computed(() => typeFilter.value === 'all' ? '安全提醒' : typeFilter.value);
const filteredList = computed(() => list.value.filter((item) => {
  const publish = String(item.publishTime || '');
  const today = new Date().toISOString().slice(0, 10);
  const month = today.slice(0, 7);
  const matchTime = timeFilter.value === 'all' || (timeFilter.value === 'today' && publish.includes(today)) || (timeFilter.value === 'month' && publish.includes(month));
  const content = `${item.title || ''}${item.content || ''}`;
  const inferredType = content.includes('安全') ? '安全提醒' : '平台通知';
  const matchType = typeFilter.value === 'all' || inferredType === typeFilter.value;
  return matchTime && matchType;
}));
onMounted(async () => {
  const res = await fetchAnnouncements();
  list.value = res.list || [];
});
const openDetail = async (item: AnnouncementItem) => {
  selected.value = item;
  if (!item.isRead) {
    try { await readAnnouncement(item.id); } catch {}
  }
};
const closeDetail = () => { selected.value = null; };
</script>

<style scoped src="./styles/announcements.css"></style>
