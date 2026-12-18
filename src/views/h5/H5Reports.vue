<template>
  <div class="reports-page">
    <div class="hero-panel"><div class="hero-title">安全报告</div></div>
    <div class="stats-strip">
      <div class="stat-card"><div class="stat-value">{{ reportList.length }}</div><div class="stat-label">当前结果</div></div>
      <div class="stat-card"><div class="stat-value">{{ filterLabel }}</div><div class="stat-label">筛选范围</div></div>
      <div class="stat-card"><div class="stat-value">{{ unreadCount }}</div><div class="stat-label">未读报告</div></div>
    </div>
    <div class="filter-bar report-filter-bar">
      <button class="filter-chip" :class="{ active: filter === 'month' }" @click="setFilter('month')">本月</button>
      <button class="filter-chip" :class="{ active: filter === 'year' }" @click="setFilter('year')">本年</button>
      <button class="filter-chip" :class="{ active: filter === 'all' }" @click="setFilter('all')">全部</button>
    </div>
    <div class="vio-head"><span>报告记录</span><span>查看详情</span></div>
    <div v-if="!reportList.length" class="report-row"><div><div class="row-id">暂无报告</div><div class="row-meta">当前驾驶员还没有生成月度安全报告</div></div><div class="row-right"><div class="row-status">空</div><div class="row-score">--</div></div></div>
    <div v-for="item in reportList" :key="item.id" class="report-row" @click="openDetail(item.id)"><div><div class="row-id">{{ item.reportTitle || item.reportMonth }}</div><div class="row-meta">月报 · {{ item.reportMonth }}</div></div><div class="row-right"><div class="row-status">{{ item.readStatus === 1 ? '已读' : '未读' }}</div><div class="row-score">{{ item.avgSessionScore ?? '--' }}分</div></div></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { fetchMonthlyReports, type MonthlyReportItem } from '@/src/api/h5-driver';
const router = useRouter();
const filter = ref<'month'|'year'|'all'>('all');
const allReportList = ref<MonthlyReportItem[]>([]);
const reportList = ref<MonthlyReportItem[]>([]);
const unreadCount = computed(() => allReportList.value.filter((item) => item.readStatus !== 1).length);
const filterLabel = computed(() => filter.value === 'month' ? '本月' : filter.value === 'year' ? '本年' : '全部');
const applyFilters = () => {
  reportList.value = allReportList.value.filter((item) => {
    const date = String(item.reportMonth || '');
    if (filter.value === 'all') return true;
    if (filter.value === 'month') return /^\d{4}-\d{2}$/.test(date) || date.startsWith(new Date().toISOString().slice(0, 7));
    return date.startsWith(String(new Date().getFullYear()));
  });
};
const setFilter = (value: 'month'|'year'|'all') => { filter.value = value; applyFilters(); };
const openDetail = (id: string | number) => router.push(`/h5/report-detail?id=${id}`);
onMounted(async () => { const page = await fetchMonthlyReports(); allReportList.value = page.records || page.list || []; applyFilters(); });
</script>

<style scoped src="./styles/reports.css"></style>
