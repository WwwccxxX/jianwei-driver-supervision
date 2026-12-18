<template>
  <div class="trips-page">
    <div class="hero-panel">
      <div class="hero-title">历史回放</div>
    </div>
    <div class="section-head">
      <div class="section-stats">
        <div class="section-pill"><span>进行中</span><strong>{{ activeTrip ? '1' : '0' }}</strong></div>
        <div class="section-pill"><span>历史回放</span><strong>{{ history.length }}</strong></div>
        <select v-model="riskLabel" class="section-select" @change="onRiskChange"><option>全部</option><option>安全行程</option><option>风险行程</option></select>
      </div>
    </div>
    <div class="filter-bar compact-filter-bar">
      <input v-model="searchDate" class="date-picker" type="date" @change="loadTrips" />
      <button v-if="showClear" class="clear-filter" @click="clearFilters">×</button>
    </div>
    <div v-if="activeTrip" class="running-card">
      <div class="running-label">进行中行程</div>
      <div class="running-id">{{ activeTrip.id }}</div>
      <div class="running-time">{{ activeTrip.startTime }}</div>
    </div>
    <div class="vio-head"><span>历史回放</span><span>回放</span></div>
    <div v-if="!history.length" class="empty-card">当前筛选条件下暂无行程记录</div>
    <div v-for="item in history" :key="item.id" class="history-item" @click="openPlayback(item.id)">
      <div><div class="history-id">{{ item.id }}</div><div class="history-time">{{ item.startTime }} - {{ item.endTime }}</div><div class="history-meta">{{ item.durationText }} · 违规 {{ item.violations }} 次 · {{ item.score }}分</div></div>
      <div class="playback-link">查看回放</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { fetchTrips, type TripItem } from '@/src/api/h5-driver';
const router = useRouter();
const activeTrip = ref<{id:string;startTime:string}|null>(null);
const history = ref<TripItem[]>([]);
const searchDate = ref('');
const riskLabel = ref('全部');
const showClear = ref(false);
const loadTrips = async () => {
  const risk = riskLabel.value === '安全行程' ? 'safe' : riskLabel.value === '风险行程' ? 'risk' : 'all';
  const res = await fetchTrips({ date: searchDate.value || undefined, risk });
  activeTrip.value = res.activeTrip;
  history.value = res.history || [];
  showClear.value = !!(searchDate.value || risk !== 'all');
};
const onRiskChange = () => loadTrips();
const clearFilters = () => { searchDate.value = ''; riskLabel.value = '全部'; loadTrips(); };
const openPlayback = (tripId: string) => router.push(`/h5/playback?tripId=${tripId}`);
onMounted(loadTrips);
</script>

<style scoped src="./styles/trips.css"></style>
