<template>
  <div v-if="report" class="detail-page">
    <div class="hero-panel">
      <div class="hero-title">安全报告详情</div>
      <div class="hero-sub">按月查看驾驶安全报告、评分与详细分析内容。</div>
    </div>

    <div class="stats-strip">
      <div class="stat-card"><div class="stat-value">{{ report.avgSessionScore ?? '--' }}</div><div class="stat-label">安全评分</div></div>
      <div class="stat-card"><div class="stat-value">{{ report.reportMonth }}</div><div class="stat-label">所属月份</div></div>
      <div class="stat-card"><div class="stat-value">{{ report.readStatus === 1 ? '已读' : '未读' }}</div><div class="stat-label">阅读状态</div></div>
    </div>

    <div class="detail-card">
      <div class="detail-head">
        <div class="detail-type">月报</div>
        <div class="detail-title">{{ report.reportTitle || report.reportMonth }} 安全报告</div>
        <div class="detail-meta">{{ report.reportMonth }} · {{ report.readStatus === 1 ? '已读' : '未读' }}</div>
      </div>
      <div class="detail-content"><div v-for="(node,index) in reportNodes" :key="index" :class="node.className">{{ node.text }}</div></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { fetchMonthlyReportDetail, type MonthlyReportItem } from '@/src/api/h5-driver';
const route = useRoute();
const report = ref<MonthlyReportItem | null>(null);
const reportNodes = ref<{ className: string; text: string }[]>([]);
const markdownToNodes = (markdown: string) => String(markdown || '').split('\n').filter(Boolean).map((line) => ({ className: line.startsWith('# ') ? 'md-h1' : line.startsWith('## ') ? 'md-h2' : line.startsWith('- ') ? 'md-li' : 'md-p', text: line.startsWith('# ') ? line.slice(2) : line.startsWith('## ') ? line.slice(3) : line.startsWith('- ') ? `• ${line.slice(2)}` : line }));
onMounted(async () => { const id = String(route.query.id || ''); report.value = await fetchMonthlyReportDetail(id); reportNodes.value = markdownToNodes(report.value.reportMarkdown || ''); });
</script>

<style scoped src="./styles/report-detail.css"></style>
