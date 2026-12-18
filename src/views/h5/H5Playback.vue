<template>
  <div v-if="playback" class="playback-page">
    <div class="hero-panel">
      <div class="hero-title">行程回放</div>
    </div>

    <div class="stats-strip">
      <div class="stat-card"><div class="stat-value">{{ playback.score }}</div><div class="stat-label">安全评分</div></div>
      <div class="stat-card"><div class="stat-value">{{ playback.violations }}</div><div class="stat-label">违规次数</div></div>
      <div class="stat-card"><div class="stat-value">{{ playback.durationText }}</div><div class="stat-label">行程时长</div></div>
    </div>

    <div class="playback-stage">
      <div class="playback-id">行程 {{ playback.tripId }}</div>
      <div class="playback-screen-wrap">
        <video
          v-if="playback.videoUrl"
          ref="videoRef"
          :src="playback.videoUrl"
          class="playback-screen playback-video"
          playsinline
          preload="metadata"
          @timeupdate="handleTimeUpdate"
          @loadedmetadata="handleLoadedMetadata"
        />
        <div v-else class="playback-screen playback-empty">未匹配到 VOD 回放地址</div>
      </div>
      <div class="playback-controls">
        <button class="control-btn primary" :disabled="!playback.videoUrl" @click="togglePlay">{{ isPlaying ? '暂停' : '播放' }}</button>
        <div class="time-text">{{ currentTimeText }}</div>
        <input class="progress-range" type="range" min="0" :max="durationSeconds || 0" :value="currentSeconds" @input="handleSeek" />
        <div class="time-text">{{ durationText }}</div>
      </div>
      <div class="timeline-note">{{ playback.startTime }} - {{ playback.endTime }} · {{ playback.durationText }} · {{ playback.score }}分 · 违规 {{ playback.violations }} 次</div>
    </div>

    <div class="timeline-title">行为日志</div>
    <div v-if="playback.logs.length" class="timeline-list">
      <button v-for="log in playback.logs" :key="log.id" class="timeline-item timeline-button" @click="jumpToLog(log)">
        <div class="timeline-content">
          <div class="timeline-label">{{ log.msg }}</div>
          <div class="timeline-note">{{ log.time }} · {{ log.type === 'danger' ? '高风险' : '提醒' }}</div>
        </div>
      </button>
    </div>
    <div v-else class="timeline-item"><div class="timeline-content"><div class="timeline-label">暂无违规日志</div><div class="timeline-note">本次行程未返回违规时间点。</div></div></div>
  </div>
  <div v-else class="playback-page">
    <div class="hero-panel">
      <div class="hero-title">行程回放</div>
      <div class="hero-sub">请从行程记录页进入历史回放页面。</div>
    </div>
    <div class="timeline-item empty-card"><div class="timeline-content"><div class="timeline-label">未找到对应行程</div><div class="timeline-note">请先从行程页进入历史回放，或确认该行程已结束。</div></div></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { fetchTrips, type TripItem } from '@/src/api/h5-driver';

const route = useRoute();
const videoRef = ref<HTMLVideoElement | null>(null);
const currentSeconds = ref(0);
const durationSeconds = ref(0);
const isPlaying = ref(false);

type PlaybackLog = { id: string; time: string; msg: string; type: 'danger' | 'warn'; startOffsetSeconds?: number | null };
type PlaybackState = {
  tripId: string;
  startTime: string;
  endTime: string;
  durationText: string;
  score: number | string;
  violations: number;
  videoUrl?: string;
  logs: PlaybackLog[];
};

const playback = ref<PlaybackState | null>(null);

const formatDuration = (seconds: number) => {
  const total = Math.max(0, Math.floor(seconds || 0));
  const hours = Math.floor(total / 3600).toString().padStart(2, '0');
  const minutes = Math.floor((total % 3600) / 60).toString().padStart(2, '0');
  const secs = Math.floor(total % 60).toString().padStart(2, '0');
  return `${hours}:${minutes}:${secs}`;
};

const currentTimeText = computed(() => formatDuration(currentSeconds.value));
const durationText = computed(() => durationSeconds.value > 0 ? formatDuration(durationSeconds.value) : (playback.value?.durationText || '00:00:00'));

const mapTripToPlayback = (trip: TripItem): PlaybackState => ({
  tripId: trip.id,
  startTime: trip.startTime,
  endTime: trip.endTime,
  durationText: trip.durationText,
  score: trip.score,
  violations: trip.violations,
  videoUrl: trip.videoUrl || trip.playbackUrl,
  logs: Array.isArray(trip.logs)
    ? trip.logs.map((log, index) => ({
        id: String(log.id || `${trip.id}-${index}`),
        time: String(log.time || '00:00:00'),
        msg: String(log.msg || '异常驾驶行为'),
        type: log.type === 'danger' ? 'danger' : 'warn',
        startOffsetSeconds: typeof log.startOffsetSeconds === 'number' ? log.startOffsetSeconds : null,
      }))
    : [],
});

const handleLoadedMetadata = () => {
  durationSeconds.value = Math.floor(videoRef.value?.duration || 0);
};

const handleTimeUpdate = () => {
  currentSeconds.value = Math.floor(videoRef.value?.currentTime || 0);
  isPlaying.value = Boolean(videoRef.value && !videoRef.value.paused);
};

const togglePlay = async () => {
  if (!videoRef.value) return;
  if (videoRef.value.paused) {
    await videoRef.value.play();
    isPlaying.value = true;
    return;
  }
  videoRef.value.pause();
  isPlaying.value = false;
};

const handleSeek = (event: Event) => {
  const nextValue = Number((event.target as HTMLInputElement).value || 0);
  if (!videoRef.value) return;
  videoRef.value.currentTime = nextValue;
  currentSeconds.value = nextValue;
};

const jumpToLog = async (log: PlaybackLog) => {
  if (!videoRef.value) return;
  const seconds = typeof log.startOffsetSeconds === 'number'
    ? log.startOffsetSeconds
    : String(log.time || '00:00:00').split(':').map(Number).reduce((acc, value, index) => acc + value * Math.pow(60, 2 - index), 0);
  videoRef.value.currentTime = seconds;
  currentSeconds.value = seconds;
  await videoRef.value.play().catch(() => undefined);
  isPlaying.value = true;
};

onMounted(async () => {
  const tripId = String(route.query.tripId || '');
  const trips = await fetchTrips();
  const target = (trips.history || []).find((item) => item.id === tripId) || null;
  playback.value = target ? mapTripToPlayback(target) : null;
});
</script>

<style scoped src="./styles/playback.css"></style>
