<script setup lang="ts">
import { ref, onMounted, nextTick, watch, computed } from 'vue';
import * as echarts from 'echarts';
import {
  Users, Route, Activity, Globe,
  TrendingUp, Search, Filter,
  Building2, ChevronUp, ChevronDown
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { fetchSuperAdminPartners } from '../../api/auth';

const props = defineProps<{ activeSubTab: string; }>();
const { themeClasses, currentTheme } = useTheme();
const mainTrendRef = ref<HTMLElement | null>(null);
let myChart: echarts.ECharts | null = null;
const partnerKeyword = ref('');
const partners = ref<{ name: string; admins: number; drivers: number; trips: number; durationText: string; status: string }[]>([]);

const globalStats = computed(() => [
  { label: '合作企业', value: partners.value.length, unit: '家', icon: Building2, color: 'text-rose-500', trend: '实时' },
  { label: '企业管理员', value: partners.value.reduce((sum, item) => sum + item.admins, 0), unit: '人', icon: Users, color: 'text-emerald-500', trend: '实时' },
  { label: '合作中企业', value: partners.value.filter(item => item.status === '正常').length, unit: '家', icon: Route, color: 'text-indigo-500', trend: '实时' },
  { label: '区域覆盖', value: Math.max(1, partners.value.length), unit: '个', icon: Globe, color: 'text-amber-500', trend: '同步' },
]);

const chartTimeRange = ref<'month' | 'year'>('month');
const initChart = async () => {
  await nextTick();
  if (!mainTrendRef.value) return;
  if (myChart) myChart.dispose();
  myChart = echarts.init(mainTrendRef.value);
  const isDark = currentTheme.value !== 'snow';
  const gridColor = isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)';
  const textColor = isDark ? 'rgba(255,255,255,0.3)' : 'rgba(0,0,0,0.4)';
  const xAxisData = chartTimeRange.value === 'month' ? Array.from({length: 30}, (_, i) => `${i + 1}日`) : ['1月','2月','3月','4月','5月','6月','7月','8月','9月','10月','11月','12月'];
  const enterpriseSeries = chartTimeRange.value === 'month' ? Array.from({length: 30}, () => partners.value.length) : Array.from({length: 12}, () => partners.value.length);
  const adminSeries = chartTimeRange.value === 'month' ? Array.from({length: 30}, () => partners.value.reduce((sum, item) => sum + item.admins, 0)) : Array.from({length: 12}, () => partners.value.reduce((sum, item) => sum + item.admins, 0));
  myChart.setOption({
    backgroundColor: 'transparent', tooltip: { trigger: 'axis', backgroundColor: isDark ? '#1a1a2e' : '#fff', borderColor: isDark ? '#333' : '#eee', textStyle: { color: isDark ? '#fff' : '#000' } },
    legend: { show: true, top: 0, right: 0, textStyle: { color: textColor, fontWeight: 'bold', fontSize: 10 } },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: xAxisData, axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: textColor, fontSize: 10 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: gridColor, type: 'dashed' } }, axisLabel: { color: textColor, fontSize: 10 } },
    series: [
      { name: '合作企业', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, lineStyle: { width: 3 }, data: enterpriseSeries, itemStyle: { color: '#6366f1' } },
      { name: '企业管理员', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6, lineStyle: { width: 3, type: 'dashed' }, data: adminSeries, itemStyle: { color: '#ec4899' } }
    ]
  });
};

const loadPartners = async () => { partners.value = await fetchSuperAdminPartners({ keyword: partnerKeyword.value || undefined }); };

onMounted(async () => { await loadPartners(); if (props.activeSubTab === 'overview') initChart(); });
watch([() => props.activeSubTab, currentTheme, chartTimeRange], () => { if (props.activeSubTab === 'overview') nextTick(initChart); });
watch(partnerKeyword, () => { if (props.activeSubTab === 'users') loadPartners(); });

const sortBy = ref<string>('');
const sortOrder = ref<'asc' | 'desc'>('asc');
const toggleSort = (key: string) => { if (sortBy.value === key) sortOrder.value = sortOrder.value === 'asc' ? 'desc' : 'asc'; else { sortBy.value = key; sortOrder.value = 'asc'; } };
const sortedPartners = computed(() => {
  if (!sortBy.value) return partners.value;
  return [...partners.value].sort((a, b) => {
    const valA = a[sortBy.value as keyof typeof a] as any;
    const valB = b[sortBy.value as keyof typeof b] as any;
    if (sortOrder.value === 'asc') return valA > valB ? 1 : -1;
    return valA < valB ? 1 : -1;
  });
});
</script>

<template>
  <div class="space-y-10 pb-12">
    <div v-if="activeSubTab === 'overview'" class="space-y-10 animate-fade-rise">
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div v-for="s in globalStats" :key="s.label" :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between relative z-10"><span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ s.label }}</span><div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border flex items-center gap-1.5', themeClasses.item, themeClasses.border]">{{ s.trend }}</div></div>
          <div class="flex items-baseline gap-6 mt-4 relative z-10"><span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', s.color]">{{ s.value }}</span><span class="text-base font-black opacity-30">{{ s.unit }}</span></div>
          <div class="absolute -right-4 -bottom-4 opacity-[0.03] group-hover:opacity-[0.08] transition-opacity duration-500"><component :is="s.icon" :size="100" /></div>
        </div>
      </div>
      <div :class="['p-12 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
        <div class="flex items-center justify-between mb-12"><h3 class="text-2xl font-black tracking-tight">合作企业活跃走势</h3><div class="flex gap-2 p-1 bg-black/5 rounded-xl"><button @click="chartTimeRange = 'month'" :class="['px-5 py-2 rounded-lg text-[11px] font-black transition-all', chartTimeRange === 'month' ? themeClasses.accent : 'opacity-40 hover:opacity-100']">按月度</button><button @click="chartTimeRange = 'year'" :class="['px-5 py-2 rounded-lg text-[11px] font-black transition-all', chartTimeRange === 'year' ? themeClasses.accent : 'opacity-40 hover:opacity-100']">按年度</button></div></div>
        <div ref="mainTrendRef" class="w-full h-[450px]"></div>
      </div>
    </div>
    <div v-if="activeSubTab === 'users'" class="space-y-6 animate-fade-rise">
      <div class="flex items-center justify-between mb-8"><div class="relative group w-96"><Search :size="18" class="absolute left-6 top-1/2 -translate-y-1/2 opacity-20 group-focus-within:text-indigo-500 group-focus-within:opacity-100 transition-all" /><input v-model="partnerKeyword" type="text" placeholder="搜索合作企业名称..." :class="['w-full bg-black/5 border pl-14 pr-8 py-4 rounded-2xl text-sm font-bold focus:outline-none focus:border-indigo-500 transition-all', themeClasses.border]" /></div><div class="flex items-center gap-4"><button :class="['flex items-center gap-3 px-6 py-4 rounded-2xl border text-sm font-bold opacity-60 hover:opacity-100 transition-all', themeClasses.border]"><Filter :size="18" /> 实时企业列表</button></div></div>
      <div :class="['grid grid-cols-12 px-8 py-5 rounded-2xl border mb-4 text-[11px] font-black uppercase tracking-widest opacity-40', themeClasses.border]"><div class="col-span-4">企业名称</div><div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer" @click="toggleSort('admins')">管理员数量</div><div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer" @click="toggleSort('drivers')">驾驶员数量</div><div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer" @click="toggleSort('trips')">累计行程</div><div class="col-span-1 text-center">合作起始</div><div class="col-span-1 text-right">状态</div></div>
      <div v-for="p in sortedPartners" :key="p.name" :class="['grid grid-cols-12 items-center px-8 py-6 rounded-3xl border mb-4 transition-all group hover:border-indigo-500/30', themeClasses.surface, themeClasses.border, p.status === '禁用' ? 'opacity-60' : '']"><div class="col-span-4 flex items-center gap-5"><div :class="['w-14 h-14 rounded-2xl flex items-center justify-center font-mono text-xl font-black bg-black/5 group-hover:scale-105 transition-transform text-indigo-500']">{{ p.name.charAt(0) }}</div><div><p class="text-base font-black tracking-tight group-hover:text-indigo-500 transition-colors">{{ p.name }}</p></div></div><div class="col-span-2 text-center"><span class="text-sm font-bold opacity-60">{{ p.admins }} 位</span></div><div class="col-span-2 text-center"><span class="text-sm font-bold opacity-60">{{ p.drivers }} 位</span></div><div class="col-span-2 text-center"><span class="text-base font-black italic font-mono">{{ p.trips }}</span></div><div class="col-span-1 text-center"><span class="text-xs font-bold opacity-40">{{ p.durationText }}</span></div><div class="col-span-1 flex items-center justify-end"><span :class="['px-4 py-2 rounded-lg text-[11px] font-black uppercase border', p.status === '正常' ? 'bg-emerald-500/5 text-emerald-600 border-emerald-500/10' : p.status === '待开通' ? 'bg-amber-500/5 text-amber-600 border-amber-500/10' : 'bg-rose-500/5 text-rose-600 border-rose-500/10']">{{ p.status }}</span></div></div>
    </div>
  </div>
</template>
