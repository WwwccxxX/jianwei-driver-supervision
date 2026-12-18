<template>
  <div class="violations-page">
    <div class="hero-panel"><div class="hero-title">我的违规</div></div>
    <div class="stats-strip">
      <div class="stat-card"><div class="stat-value">{{ list.length }}</div><div class="stat-label">记录数量</div></div>
      <div class="stat-card"><div class="stat-value">{{ riskLabel }}</div><div class="stat-label">风险筛选</div></div>
      <div class="stat-card"><div class="stat-value">{{ dateModeLabel }}</div><div class="stat-label">时间范围</div></div>
    </div>
    <div class="filter-bar">
      <select v-model="dateModeLabel" class="date-picker" @change="onDateModeChange"><option>单日</option><option>全月</option></select>
      <input v-model="searchDate" class="date-picker" type="date" @change="loadViolations" />
      <select v-model="riskLabel" class="date-picker" @change="onRiskChange"><option>全部</option><option>高风险</option><option>中风险</option></select>
      <button v-if="showClear" class="clear-filter" @click="clearFilters">×</button>
    </div>
    <div class="vio-head"><span>违规记录</span><span>处理状态</span></div>
    <div v-if="!list.length" class="empty-card">当前条件下暂无违规记录</div>
    <div v-for="item in list" :key="item.id" class="vio-row" @click="openDetail(item)">
      <div><div class="vio-type">{{ item.type }}</div><div class="vio-meta">{{ item.timeRange }} · {{ item.tripId }}</div></div>
      <div class="vio-right"><div class="vio-level">{{ item.level }}</div><div class="vio-status">{{ item.statusLabel }}</div></div>
    </div>
    <div v-if="selected" class="modal-mask" @click="closeDetail"></div>
    <div v-if="selected" class="modal-panel">
      <div class="modal-title">{{ selected.type }} · 违规详情</div>
      <div class="modal-text">时间段：{{ selected.timeRange }}</div>
      <div class="modal-text">证据：{{ selected.evidence || '暂无' }}</div>
      <div v-if="selected.videoUrl" class="video-box">
        <video ref="videoRef" controls playsinline @timeupdate="handleVideoTimeUpdate" class="detail-video">
          <source :src="selected.videoUrl" type="video/mp4" />
        </video>
        <div class="modal-text">违规开始偏移：{{ formatOffset(selected.clipStartOffsetSeconds) }}</div>
        <div class="modal-text">违规结束偏移：{{ formatOffset(selected.clipEndOffsetSeconds) }}</div>
        <div class="modal-actions">
          <button class="btn ghost" @click="replayClip">重新播放片段</button>
          <button class="btn ghost" :disabled="clipExporting" @click="exportClip">{{ clipExporting ? '导出中...' : '导出违规片段' }}</button>
        </div>
      </div>
      <div v-else class="modal-text">暂无可用回放视频</div>
      <div v-if="selected.status === 'pending_cancellation'" class="modal-text" style="color: #f59e0b; font-weight: bold;">申诉状态：审核中</div>
      <div v-if="selected.status === 'revoked'" class="modal-text" style="color: #10b981; font-weight: bold;">申诉状态：已通过（违规已撤销）</div>
      <textarea v-model="appealReason" class="textarea" placeholder="请详细描述申诉理由..." :disabled="selected.status === 'pending_cancellation' || selected.status === 'revoked'"></textarea>
      <div class="upload-box"><input type="file" @change="chooseAttachment" :disabled="selected.status === 'pending_cancellation' || selected.status === 'revoked'" /></div>
      <div class="modal-actions"><button class="btn ghost" @click="closeDetail">关闭</button><button class="btn primary" @click="submitAppealAction" :disabled="selected.status === 'pending_cancellation' || selected.status === 'revoked'">{{ selected.status === 'pending_cancellation' ? '审核中' : selected.status === 'revoked' ? '已撤销' : '提交申诉' }}</button></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue';
import { fetchViolations, fetchViolationPlayback, submitViolationAppeal, exportViolationClip, type ViolationItem } from '@/src/api/h5-driver';
const list = ref<(ViolationItem & { timeRange: string; statusLabel: string })[]>([]);
const selected = ref<(ViolationItem & { timeRange: string; statusLabel: string }) | null>(null);
const videoRef = ref<HTMLVideoElement | null>(null);
const clipExporting = ref(false);
const appealReason = ref('');
const attachmentName = ref('');
const dateModeLabel = ref('单日');
const searchDate = ref('');
const riskLabel = ref('全部');
const showClear = ref(false);
const loadViolations = async () => {
  const level = riskLabel.value === '高风险' ? 'high' : riskLabel.value === '中风险' ? 'medium' : 'all';
  const scope = dateModeLabel.value === '全月' ? 'month' : 'day';
  const res = await fetchViolations({ date: searchDate.value || '', level, scope });
  const raw = res.records || res.list || [];
  list.value = raw.map((item) => ({
    ...item,
    timeRange: item.endTime ? `${item.time} - ${item.endTime}` : item.time || '',
    statusLabel: item.status === 'pending_cancellation' ? '申诉中' : item.status === 'revoked' ? '已撤销' : '已生效'
  }));
  showClear.value = !!(searchDate.value || riskLabel.value !== '全部' || dateModeLabel.value !== '单日');
};
const onDateModeChange = () => { searchDate.value = ''; loadViolations(); };
const onRiskChange = () => loadViolations();
const clearFilters = () => { dateModeLabel.value='单日'; searchDate.value=''; riskLabel.value='全部'; loadViolations(); };
const openDetail = async (item: ViolationItem & { timeRange: string; statusLabel: string }) => {
  selected.value = { ...item };
  appealReason.value = item.appealReason || '';
  attachmentName.value = '';
  try {
    const playback = await fetchViolationPlayback(item.id);
    if (playback) {
      selected.value = { ...selected.value, ...playback };
    }
  } catch {
    // keep base violation detail visible even if playback fails
  }
  await nextTick();
  const video = videoRef.value;
  const startAt = Math.max(0, selected.value?.clipStartOffsetSeconds || 0);
  if (video && selected.value?.videoUrl) {
    const applySeek = () => {
      try {
        video.currentTime = startAt;
        void video.play().catch(() => undefined);
      } catch {
        // ignore media seek/play timing errors
      }
    };
    if (video.readyState >= 1) applySeek();
    else video.onloadedmetadata = () => applySeek();
  }
};
const closeDetail = () => { selected.value = null; appealReason.value = ''; attachmentName.value = ''; };
const chooseAttachment = (event: Event) => { const target = event.target as HTMLInputElement; attachmentName.value = target.files?.[0]?.name || ''; };
const handleVideoTimeUpdate = () => {
  const video = videoRef.value;
  const endOffset = selected.value?.clipEndOffsetSeconds;
  if (!video || endOffset == null) return;
  if (video.currentTime >= endOffset) video.pause();
};
const replayClip = () => {
  const video = videoRef.value;
  const startAt = Math.max(0, selected.value?.clipStartOffsetSeconds || 0);
  if (!video || !selected.value?.videoUrl) return;
  try {
    video.currentTime = startAt;
    void video.play().catch(() => undefined);
  } catch {
    // ignore media seek/play timing errors
  }
};
const exportClip = async () => {
  if (!selected.value?.id) return;
  clipExporting.value = true;
  try {
    const result = await exportViolationClip(selected.value.id);
    if (result?.clipUrl) {
      window.open(result.clipUrl, '_blank', 'noopener,noreferrer');
    }
  } catch (error: any) {
    window.alert(error?.message || '导出违规片段失败');
  } finally {
    clipExporting.value = false;
  }
};
const formatOffset = (seconds?: number | null) => {
  if (seconds == null || Number.isNaN(seconds)) return '--';
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = seconds % 60;
  return [h, m, s].map((v) => String(v).padStart(2, '0')).join(':');
};
const submitAppealAction = async () => {
  if (!selected.value || !appealReason.value.trim()) {
    window.alert('请填写申诉理由');
    return;
  }
  if (selected.value.status === 'pending_cancellation') {
    window.alert('该违规已提交申诉，请等待审核');
    return;
  }
  try {
    await submitViolationAppeal(selected.value.id, { reason: appealReason.value.trim() });
    window.alert('申诉已提交，请等待审核');
    closeDetail();
    await loadViolations();
  } catch (error: any) {
    window.alert(error?.message || '申诉提交失败');
  }
};
onMounted(loadViolations);
</script>

<style scoped src="./styles/violations.css"></style>
