<script setup lang="ts">
import { ref, onMounted, nextTick, watch, computed } from 'vue';
import * as echarts from 'echarts';
import { 
  Users, Route, Activity, Globe,
  TrendingUp, ArrowUpRight, Search, Filter,
  Building2, ChevronUp, ChevronDown
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme } = useTheme();
const mainTrendRef = ref<HTMLElement | null>(null);
let myChart: echarts.ECharts | null = null;

const globalStats = [
  { label: '累计运行行程', value: '1,280,450', unit: '次', icon: Route, color: 'text-indigo-500', trend: '+12.5%' },
  { label: '活跃使用者', value: '42,890', unit: '人', icon: Users, color: 'text-emerald-500', trend: '+5.2%' },
  { label: '使用企业', value: '856', unit: '家', icon: Building2, color: 'text-rose-500', trend: '+18%' },
  { label: '区域覆盖', value: '12', unit: '个', icon: Globe, color: 'text-amber-500', trend: '稳定' },
];

const users = [
  { name: '顺风物流集团', role: '企业管理员', status: '正常', trips: '12.5w', lastActive: '2h前' },
  { name: '极速冷链', role: '企业管理员', status: '异常', trips: '8.2w', lastActive: '1m前' },
  { name: '王力群', role: '个人用户', status: '正常', trips: '450', lastActive: '5h前' },
  { name: '平安货运', role: '企业管理员', status: '正常', trips: '24.1w', lastActive: '刚刚' },
  { name: '中铁运输部', role: '企业管理员', status: '正常', trips: '31.2w', lastActive: '10h前' },
];

const chartTimeRange = ref<'month' | 'year'>('month');

const initChart = async () => {
  await nextTick();
  if (!mainTrendRef.value) return;

  if (myChart) myChart.dispose();
  myChart = echarts.init(mainTrendRef.value);
  
  const isDark = currentTheme.value !== 'snow';
  const gridColor = isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)';
  const textColor = isDark ? 'rgba(255,255,255,0.3)' : 'rgba(0,0,0,0.4)';

  const xAxisData = chartTimeRange.value === 'month' 
    ? Array.from({length: 30}, (_, i) => `${i + 1}日`)
    : ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'];

  const userSeries = chartTimeRange.value === 'month'
    ? Array.from({length: 30}, () => Math.floor(Math.random() * 5000) + 10000)
    : [12000, 15000, 18000, 16000, 21000, 25000, 28000, 31000, 29000, 35000, 38000, 42000];

  const adminSeries = chartTimeRange.value === 'month'
    ? Array.from({length: 30}, () => Math.floor(Math.random() * 500) + 1000)
    : [800, 950, 1100, 1050, 1300, 1500, 1650, 1800, 1750, 2100, 2300, 2600];

  myChart.setOption({
    backgroundColor: 'transparent',
    tooltip: { 
      trigger: 'axis',
      backgroundColor: isDark ? '#1a1a2e' : '#fff',
      borderColor: isDark ? '#333' : '#eee',
      textStyle: { color: isDark ? '#fff' : '#000' }
    },
    legend: {
      show: true,
      top: 0,
      right: 0,
      textStyle: { color: textColor, fontWeight: 'bold', fontSize: 10 }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
    xAxis: { 
      type: 'category', 
      boundaryGap: false, 
      data: xAxisData, 
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: textColor, fontSize: 10 }
    },
    yAxis: { 
      type: 'value', 
      splitLine: { lineStyle: { color: gridColor, type: 'dashed' } },
      axisLabel: { color: textColor, fontSize: 10 }
    },
    series: [
      {
        name: '全部用户',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 3 },
        data: userSeries,
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(99, 102, 241, 0.2)' },
            { offset: 1, color: 'rgba(99, 102, 241, 0)' }
          ])
        },
        itemStyle: { color: '#6366f1' }
      },
      {
        name: '全部管理员',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 3, type: 'dashed' },
        data: adminSeries,
        itemStyle: { color: '#ec4899' }
      }
    ]
  });
};

onMounted(() => {
  if (props.activeSubTab === 'overview') initChart();
});

watch([() => props.activeSubTab, currentTheme, chartTimeRange], () => {
    if (props.activeSubTab === 'overview') {
        nextTick(initChart);
    }
});

const partners = ref([
  { name: '顺丰速运', admins: 12, drivers: 450, trips: '15.2w', duration: '2.5年', status: '正常' },
  { name: '极兔国际', admins: 8, drivers: 320, trips: '8.4w', duration: '1.2年', status: '正常' },
  { name: '中铁快运', admins: 24, drivers: 1200, trips: '42.9w', duration: '5年', status: '正常' },
  { name: '美团自营', admins: 15, drivers: 800, trips: '22.1w', duration: '3.1年', status: '禁用' },
]);

// --- Sorting Logic ---
const sortBy = ref<string>('');
const sortOrder = ref<'asc' | 'desc'>('asc');

const toggleSort = (key: string) => {
  if (sortBy.value === key) {
    sortOrder.value = sortOrder.value === 'asc' ? 'desc' : 'asc';
  } else {
    sortBy.value = key;
    sortOrder.value = 'asc';
  }
};

const sortedPartners = computed(() => {
  if (!sortBy.value) return partners.value;
  
  const parseValue = (item: any, key: string) => {
    const val = item[key];
    if (key === 'trips') return parseFloat(val.replace('w', '')) * 10000;
    if (key === 'duration') return parseFloat(val.replace('年', ''));
    return val;
  };

  return [...partners.value].sort((a, b) => {
    const valA = parseValue(a, sortBy.value);
    const valB = parseValue(b, sortBy.value);
    
    if (sortOrder.value === 'asc') {
      return valA > valB ? 1 : -1;
    } else {
      return valA < valB ? 1 : -1;
    }
  });
});

const togglePartnerStatus = (p: any) => {
  p.status = p.status === '正常' ? '禁用' : '正常';
};
</script>

<template>
  <div class="space-y-10 pb-12">
    <div v-if="activeSubTab === 'overview'" class="space-y-10 animate-fade-rise">
      <!-- Mega Stats (Unified with Admin UI) -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div 
          v-for="s in globalStats" 
          :key="s.label" 
          :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]"
        >
          <div class="flex items-center justify-between relative z-10">
             <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ s.label }}</span>
             <div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border flex items-center gap-1.5', themeClasses.item, themeClasses.border, s.trend.startsWith('+') ? 'text-emerald-500 border-emerald-500/20' : '']">
                <TrendingUp v-if="s.trend.startsWith('+')" :size="10" />
                {{ s.trend }}
             </div>
          </div>
          <div class="flex items-baseline gap-6 mt-4 relative z-10">
            <span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', s.color]">{{ s.value }}</span>
            <span class="text-base font-black opacity-30">{{ s.unit }}</span>
          </div>
          <!-- Background Pattern -->
          <div class="absolute -right-4 -bottom-4 opacity-[0.03] group-hover:opacity-[0.08] transition-opacity duration-500">
             <component :is="s.icon" :size="100" />
          </div>
        </div>
      </div>

      <!-- Main Graph -->
      <div :class="['p-12 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
        <div class="flex items-center justify-between mb-12">
          <h3 class="text-2xl font-black tracking-tight">全域行程活跃度走势</h3>
          <div class="flex gap-2 p-1 bg-black/5 rounded-xl">
             <button 
              @click="chartTimeRange = 'month'"
              :class="['px-5 py-2 rounded-lg text-[11px] font-black transition-all', chartTimeRange === 'month' ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
             >按月度</button>
             <button 
              @click="chartTimeRange = 'year'"
              :class="['px-5 py-2 rounded-lg text-[11px] font-black transition-all', chartTimeRange === 'year' ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
             >按年度</button>
          </div>
        </div>
        <div ref="mainTrendRef" class="w-full h-[450px]"></div>
      </div>
    </div>

    <!-- Partner Enterprises List -->
    <div v-if="activeSubTab === 'users'" class="space-y-6 animate-fade-rise">
       <div class="flex items-center justify-between mb-8">
          <div class="relative group w-96">
             <Search :size="18" class="absolute left-6 top-1/2 -translate-y-1/2 opacity-20 group-focus-within:text-indigo-500 group-focus-within:opacity-100 transition-all" />
             <input type="text" placeholder="搜索合作企业名称..." :class="['w-full bg-black/5 border pl-14 pr-8 py-4 rounded-2xl text-sm font-bold focus:outline-none focus:border-indigo-500 transition-all', themeClasses.border]" />
          </div>
          <div class="flex items-center gap-4">
             <button :class="['flex items-center gap-3 px-6 py-4 rounded-2xl border text-sm font-bold opacity-60 hover:opacity-100 transition-all', themeClasses.border]">
              <Filter :size="18" /> 高级筛选
            </button>
          </div>
       </div>

       <!-- Table Header -->
        <div :class="['grid grid-cols-12 px-8 py-5 rounded-2xl border mb-4 text-[11px] font-black uppercase tracking-widest opacity-40', themeClasses.border]">
          <div class="col-span-3">企业名称</div>
          <div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer hover:opacity-100 transition-opacity group/head" @click="toggleSort('admins')">
            管理员数量
            <div class="flex flex-col -gap-1">
              <ChevronUp :size="12" :class="sortBy === 'admins' && sortOrder === 'asc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
              <ChevronDown :size="12" :class="sortBy === 'admins' && sortOrder === 'desc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
            </div>
          </div>
          <div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer hover:opacity-100 transition-opacity group/head" @click="toggleSort('drivers')">
            驾驶员数量
            <div class="flex flex-col -gap-1">
              <ChevronUp :size="12" :class="sortBy === 'drivers' && sortOrder === 'asc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
              <ChevronDown :size="12" :class="sortBy === 'drivers' && sortOrder === 'desc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
            </div>
          </div>
          <div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer hover:opacity-100 transition-opacity group/head" @click="toggleSort('trips')">
            累计行程
            <div class="flex flex-col -gap-1">
              <ChevronUp :size="12" :class="sortBy === 'trips' && sortOrder === 'asc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
              <ChevronDown :size="12" :class="sortBy === 'trips' && sortOrder === 'desc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
            </div>
          </div>
          <div class="col-span-2 flex items-center justify-center gap-2 cursor-pointer hover:opacity-100 transition-opacity group/head" @click="toggleSort('duration')">
            合作时间
            <div class="flex flex-col -gap-1">
              <ChevronUp :size="12" :class="sortBy === 'duration' && sortOrder === 'asc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
              <ChevronDown :size="12" :class="sortBy === 'duration' && sortOrder === 'desc' ? 'text-indigo-500 opacity-100 scale-125' : 'opacity-20 group-hover/head:opacity-50'" />
            </div>
          </div>
          <div class="col-span-1 text-right">状态控制</div>
       </div>

       <div v-for="p in sortedPartners" :key="p.name" :class="['grid grid-cols-12 items-center px-8 py-6 rounded-3xl border mb-4 transition-all group hover:border-indigo-500/30', themeClasses.surface, themeClasses.border, p.status === '禁用' ? 'opacity-60' : '']">
         <div class="col-span-3 flex items-center gap-5">
            <div :class="['w-14 h-14 rounded-2xl flex items-center justify-center font-mono text-xl font-black bg-black/5 group-hover:scale-105 transition-transform text-indigo-500']">
              {{ p.name.charAt(0) }}
            </div>
            <div>
              <p class="text-base font-black tracking-tight group-hover:text-indigo-500 transition-colors">{{ p.name }}</p>
            </div>
         </div>
         <div class="col-span-2 text-center">
            <span class="text-sm font-bold opacity-60">{{ p.admins }} 位</span>
         </div>
         <div class="col-span-2 text-center">
            <span class="text-sm font-bold opacity-60">{{ p.drivers }} 位</span>
         </div>
         <div class="col-span-2 text-center">
            <span class="text-base font-black italic font-mono">{{ p.trips }}</span>
         </div>
         <div class="col-span-2 text-center">
            <span class="text-xs font-bold opacity-40">{{ p.duration }}</span>
         </div>
         <div class="col-span-1 flex items-center justify-end gap-3">
            <button @click="togglePartnerStatus(p)" :class="['px-4 py-2 rounded-lg text-[11px] font-black uppercase border transition-all', p.status === '正常' ? 'bg-emerald-500/5 text-emerald-600 border-emerald-500/10 hover:bg-rose-500/10 hover:text-rose-600 hover:border-rose-500' : 'bg-rose-500/5 text-rose-600 border-rose-500/10 hover:bg-emerald-500/10 hover:text-emerald-600 hover:border-emerald-500']">
               {{ p.status }}
            </button>
         </div>
       </div>
    </div>
  </div>
</template>

<style scoped>
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
@keyframes fade-rise { from { opacity: 0; transform: translateY(15px); } to { opacity: 1; transform: translateY(0); } }
</style>

