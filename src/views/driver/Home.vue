<script setup lang="ts">
import { ref, onMounted, nextTick, computed } from 'vue';
import * as echarts from 'echarts';
import { Route, Star, TrendingUp, Calendar } from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { fetchDriverHome, fetchDriverTrips } from '../../api/driver';

const props = defineProps<{ activeSubTab: string; }>();
const { themeClasses } = useTheme();
const tripChartRef = ref<HTMLElement | null>(null);
const homeData = ref<any>(null);
const weeklyTripSeries = ref<number[]>([0, 0, 0, 0, 0, 0, 0]);

const stats = computed(() => {
  const totalWeekTrips = weeklyTripSeries.value.reduce((sum, item) => sum + item, 0);
  return [
    { label: '今日行程数', value: String(homeData.value?.todayTrips ?? 0), unit: '趟', trend: '实时', color: 'text-blue-500', icon: Route },
    { label: '本周安全评分', value: String(homeData.value?.weeklyScore ?? 0), unit: '分', trend: '实时', color: 'text-emerald-500', icon: Star },
    { label: '本周行程数', value: String(homeData.value?.weeklyTrips ?? totalWeekTrips), unit: '趟', trend: '近7日', color: 'text-indigo-500', icon: Calendar },
  ];
});

const initCharts = () => {
  if (!tripChartRef.value) return;
  if (echarts.getInstanceByDom(tripChartRef.value)) echarts.dispose(tripChartRef.value);
  const chart = echarts.init(tripChartRef.value);
  chart.setOption({
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis', backgroundColor: '#111', textStyle: { color: '#fff' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'], axisLine: { show: false }, axisLabel: { color: 'rgba(0,0,0,0.4)', fontSize: 10 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', opacity: 0.1 } }, axisLabel: { color: 'rgba(0,0,0,0.4)', fontSize: 10 } },
    series: [{ name: '行程数', data: weeklyTripSeries.value, type: 'bar', barWidth: '40%', itemStyle: { borderRadius: [8, 8, 0, 0], color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: '#6366f1' }, { offset: 1, color: '#818cf8' }]) } }]
  });
};

const loadHome = async () => {
  const [home, trips] = await Promise.all([fetchDriverHome(), fetchDriverTrips({ page: 1, pageSize: 100 })]);
  homeData.value = home;
  const series = [0, 0, 0, 0, 0, 0, 0];
  const history = trips?.history || [];
  const now = new Date();
  const monday = new Date(now);
  const day = monday.getDay() || 7;
  monday.setDate(monday.getDate() - day + 1);
  monday.setHours(0, 0, 0, 0);
  history.forEach((item: any) => {
    const start = item.startTime ? new Date(item.startTime.replace(/-/g, '/')) : null;
    if (!start || Number.isNaN(start.getTime()) || start < monday) return;
    const weekday = (start.getDay() || 7) - 1;
    if (weekday >= 0 && weekday < 7) series[weekday] += 1;
  });
  weeklyTripSeries.value = series;
  await nextTick();
  initCharts();
};

onMounted(() => { loadHome(); });
</script>

<template>
  <div class="space-y-8 pb-12 animate-in fade-in slide-in-from-bottom-4 duration-700">
    <div class="grid grid-cols-1 sm:grid-cols-3 gap-6">
      <div v-for="s in stats" :key="s.label" :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]">
        <div class="flex items-center justify-between relative z-10"><span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ s.label }}</span><div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border', themeClasses.item, themeClasses.border]">{{ s.trend }}</div></div>
        <div class="flex items-baseline gap-6 mt-4 relative z-10"><span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', s.color]">{{ s.value }}</span><span class="text-base font-black opacity-30">{{ s.unit }}</span></div>
        <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="s.color"><component :is="s.icon" :size="100" /></div>
      </div>
    </div>
    <div class="grid grid-cols-1"><div :class="['p-10 rounded-[3rem] border flex flex-col h-[500px]', themeClasses.surface, themeClasses.border]"><div class="flex items-center justify-between mb-12"><div><h3 class="text-xl font-black tracking-tight uppercase">近7日真实行程分布</h3><p class="text-[10px] opacity-20 font-black uppercase tracking-[0.2em] mt-1">Trip Count Temporal Analysis Matrix</p></div><div class="p-3 rounded-2xl bg-black/5 opacity-40"><TrendingUp :size="20" /></div></div><div ref="tripChartRef" class="flex-1"></div></div></div>
  </div>
</template>
