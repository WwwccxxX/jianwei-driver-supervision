<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from 'vue';
import { 
  History, Search, Filter, Calendar, Clock, AlertCircle, 
  ChevronRight, Play, Pause, SkipBack, SkipForward,
  Maximize2, Download, Share2, FileDown, Eye,
  Activity, Gauge, ShieldAlert, CheckCircle2,
  AlertTriangle, MoreVertical, FastForward, Rewind,
  Camera, FileBarChart, FilterX, ArrowLeft, ArrowRight,
  Plus, X, Trash2, History as HistoryIcon, User, Navigation,
  FileSearch, ClipboardList, TrendingUp, Timer
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';

// --- Mock Data ---
const violationTypes = [
  '疲劳驾驶 (轻微)', '疲劳驾驶 (严重)', 
  '分心驾驶 (看手机)', '分心驾驶 (吸烟)', '分心驾驶 (喝水)',
  '重度危险情绪驾驶 (愤怒/负面)', '轻度危险情绪驾驶 (兴奋)',
  '酒驾'
];
const levels = ['low', 'medium', 'high', 'critical'] as const;
const chartColors = ['#10b981', '#3b82f6', '#6366f1', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899', '#b91c1c'];

const { themeClasses, currentTheme } = useTheme();

// --- Props & Emits ---
const props = defineProps<{
  activeSubTab: 'analysis' | 'manage' | 'requests'
}>();
const emit = defineEmits(['update:activeSubTab']);

// --- Internal State ---
const internalActiveSubTab = computed({
  get: () => props.activeSubTab || 'analysis',
  set: (val) => emit('update:activeSubTab', val)
});

// --- Modal States ---
const showAddModal = ref(false);
const showDeleteConfirm = ref(false);
const eventToDelete = ref<string | null>(null);

const showAppealDetail = ref(false);
const showGeneralDetail = ref(false);
const isReasonExpanded = ref(false);
const selectedAppeal = ref<ViolationEvent | null>(null);
const selectedEvent = ref<ViolationEvent | null>(null);
const showRejectReasonModal = ref(false);
const rejectionReason = ref('');

// --- Manual Entry State ---
const newViolation = ref({ 
  driver: '', 
  plate: '', 
  type: violationTypes[0],
  tripId: '',
  startTime: new Date().toISOString().slice(0, 16),
  endTime: new Date().toISOString().slice(0, 16),
});

const tripSearchQuery = ref('');
const showTripDropdown = ref(false);
const availableTrips = ref([
  { id: 'TRIP-102931', driver: '李强', plate: '沪A·8K102' },
  { id: 'TRIP-552011', driver: '张伟', plate: '沪A·3C221' },
  { id: 'TRIP-992011', driver: '王建国', plate: '沪A·9F001' },
  { id: 'TRIP-112033', driver: '赵敏', plate: '沪A·5M122' },
]);

const filteredTrips = computed(() => {
  const q = tripSearchQuery.value.toLowerCase();
  return availableTrips.value.filter(t => t.id.toLowerCase().includes(q) || t.driver.includes(q));
});

const selectTrip = (trip: any) => {
  newViolation.value.tripId = trip.id;
  newViolation.value.driver = trip.driver;
  newViolation.value.plate = trip.plate;
  tripSearchQuery.value = trip.id;
  showTripDropdown.value = false;
};

// --- Types ---
interface ViolationEvent {
  id: string;
  driver: string;
  plate: string;
  type: string;
  level: 'low' | 'medium' | 'high' | 'critical';
  time: string;
  duration: string;
  status: 'active' | 'revoked' | 'pending_cancellation';
  thumbnail: string;
  confidence: number;
  tripId: string;
  location?: string;
  description?: string;
}

// --- Mock Data ---

const events = ref<ViolationEvent[]>(
  Array.from({ length: 120 }).map((_, i) => ({
    id: `VIO-${(i + 1001).toString()}`,
    driver: ['李强', '张伟', '王建国', '赵敏', '孙华', '周琴'][i % 6],
    plate: `沪A·8K${i + 100}`,
    type: violationTypes[Math.floor(Math.random() * violationTypes.length)],
    level: levels[Math.floor(Math.random() * 4)],
    time: `2026-04-${Math.floor(Math.random() * 7 + 18).toString().padStart(2, '0')} ${Math.floor(Math.random() * 24).toString().padStart(2, '0')}:${Math.floor(Math.random() * 60).toString().padStart(2, '0')}:00`,
    duration: `${Math.floor(Math.random() * 10 + 2)}s`,
    status: i < 8 ? 'pending_cancellation' : (i < 20 ? 'revoked' : 'active'),
    thumbnail: `https://picsum.photos/seed/vio${i}/640/360`,
    confidence: Math.round(80 + Math.random() * 15),
    tripId: `TRIP-${Math.floor(100000 + Math.random() * 900000)}`,
    location: '上海市徐汇区龙吴路 2100 号',
    description: 'AI 深度检测识别潜在风险特征。'
  }))
);

// --- Analytics Data ---
const stats = computed(() => {
  const todayStr = '2026-04-24';
  const monthStr = '2026-04';
  return {
    day: events.value.filter(e => e.time.startsWith(todayStr)).length,
    month: events.value.filter(e => e.time.startsWith(monthStr)).length,
    year: events.value.length,
    pending: events.value.filter(e => e.status === 'pending_cancellation').length
  };
});

const driverRanking = computed(() => {
  const counts: Record<string, number> = {};
  events.value.forEach(e => {
    counts[e.driver] = (counts[e.driver] || 0) + 1;
  });
  return Object.entries(counts)
    .map(([name, count]) => ({ name, count }))
    .sort((a, b) => b.count - a.count)
    .slice(0, 5);
});

// --- Filters & Searching ---
const searchQuery = ref('');
const filterType = ref('all');
const filterLevel = ref('all');
const filterDate = ref('');
const currentPage = ref(1);
const pageSize = ref(8);

const resetFilters = () => {
  searchQuery.value = '';
  filterType.value = 'all';
  filterLevel.value = 'all';
  filterDate.value = '';
};

const levelMap: Record<string, string> = {
  low: '低风险',
  medium: '中风险',
  high: '高风险',
  critical: '极高风险'
};

const filteredEvents = computed(() => {
  const q = searchQuery.value.toLowerCase();
  return events.value.filter(e => {
    // Only show active and pending_cancellation events in the UI lists
    if (e.status === 'revoked') return false;

    const matchesSearch = e.driver.toLowerCase().includes(q) || e.plate.toLowerCase().includes(q) || e.id.toLowerCase().includes(q) || e.tripId.toLowerCase().includes(q);
    const matchesType = filterType.value === 'all' || e.type === filterType.value;
    const matchesLevel = filterLevel.value === 'all' || e.level === filterLevel.value;
    const matchesDate = !filterDate.value || e.time.startsWith(filterDate.value);
    
    let isVisibleInTab = false;
    if (internalActiveSubTab.value === 'requests') {
      isVisibleInTab = e.status === 'pending_cancellation';
    } else if (internalActiveSubTab.value === 'manage') {
      isVisibleInTab = true;
    }
    
    return matchesSearch && matchesType && matchesLevel && matchesDate && isVisibleInTab;
  });
});

const totalPages = computed(() => Math.ceil(filteredEvents.value.length / pageSize.value));
const paginatedEvents = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredEvents.value.slice(start, start + pageSize.value);
});

// --- ECharts Logic ---
const pieChartRef = ref<HTMLElement | null>(null);
const lineChartRef = ref<HTMLElement | null>(null);
const heatChartRef = ref<HTMLElement | null>(null);
let pieChart: echarts.ECharts | null = null;
let lineChart: echarts.ECharts | null = null;
let heatChart: echarts.ECharts | null = null;

const trendGranularity = ref<'day' | 'week' | 'month'>('week');

const initCharts = async () => {
  await nextTick();
  if (internalActiveSubTab.value !== 'analysis') return;

  const isDark = currentTheme.value !== 'snow';
  const textColor = isDark ? 'rgba(255,255,255,0.4)' : 'rgba(0,0,0,0.5)';
  const gridColor = isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)';

  // 1. Pie Chart: Drill down
  if (pieChartRef.value) {
    if (pieChart) pieChart.dispose();
    pieChart = echarts.init(pieChartRef.value);
    const data = violationTypes.map(t => ({
      name: t,
      value: events.value.filter(e => e.type === t).length
    }));
    pieChart.setOption({
      tooltip: { trigger: 'item', backgroundColor: '#111', textStyle: { color: '#fff' } },
      series: [{
        type: 'pie',
        radius: ['50%', '80%'],
        avoidLabelOverlap: false,
        itemStyle: { borderRadius: 12, borderColor: isDark ? '#1a1a1a' : '#fff', borderWidth: 4 },
        label: { show: false },
        emphasis: { label: { show: true, fontSize: '10', fontWeight: '900' } },
        data: data,
        color: chartColors
      }]
    });
    pieChart.on('click', (params) => {
      filterType.value = params.name;
      internalActiveSubTab.value = 'manage';
    });
  }

  // 2. Line Chart: Trends
  if (lineChartRef.value) {
    if (lineChart) lineChart.dispose();
    lineChart = echarts.init(lineChartRef.value);
    
    let xAxisData: string[] = [];
    if (trendGranularity.value === 'day') {
      xAxisData = ['00:00', '04:00', '08:00', '12:00', '16:00', '20:00', '23:59'];
    } else if (trendGranularity.value === 'week') {
      xAxisData = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
    } else {
      xAxisData = ['W1', 'W2', 'W3', 'W4'];
    }
    
    lineChart.setOption({
      grid: { top: 60, right: 30, bottom: 40, left: 50 },
      color: chartColors,
      legend: {
        show: true,
        top: 0,
        left: 20,
        itemWidth: 8,
        itemHeight: 8,
        textStyle: { color: textColor, fontSize: 10, fontWeight: 'bold' }
      },
      xAxis: {
        type: 'category',
        data: xAxisData,
        axisLine: { show: false },
        axisLabel: { color: textColor, fontSize: 10 }
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: gridColor, type: 'dashed' } },
        axisLabel: { color: textColor, fontSize: 10 }
      },
      tooltip: { 
        trigger: 'axis',
        backgroundColor: isDark ? '#111' : '#fff',
        borderColor: gridColor,
        textStyle: { color: isDark ? '#fff' : '#000', fontSize: 11 },
        borderRadius: 12,
        padding: 12
      },
      series: [
        {
          name: '总计',
          type: 'line',
          smooth: true,
          symbolSize: 8,
          lineStyle: { width: 4, color: isDark ? '#fff' : '#111827' },
          itemStyle: { color: isDark ? '#fff' : '#111827' },
          areaStyle: { 
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: isDark ? 'rgba(255, 255, 255, 0.1)' : 'rgba(17, 24, 39, 0.1)' }, 
              { offset: 1, color: 'transparent' }
            ]) 
          },
          data: xAxisData.map(() => Math.floor(Math.random() * 50 + 20))
        },
        ...violationTypes.map((t, i) => ({
          name: t,
          type: 'line',
          smooth: true,
          symbolSize: 4,
          lineStyle: { width: 2, color: chartColors[i % chartColors.length] },
          itemStyle: { color: chartColors[i % chartColors.length] },
          data: xAxisData.map(() => Math.floor(Math.random() * 15 + 2))
        }))
      ]
    });
  }

  // 3. Heatmap: Activity
  if (heatChartRef.value) {
    if (heatChart) heatChart.dispose();
    heatChart = echarts.init(heatChartRef.value);
    const hours = Array.from({ length: 24 }).map((_, i) => `${i}h`);
    const weekDays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const data = [];
    for (let i = 0; i < 7; i++) {
        for (let j = 0; j < 24; j++) {
            data.push([j, i, Math.floor(Math.random() * 8)]);
        }
    }
    heatChart.setOption({
        tooltip: { position: 'top' },
        grid: { height: '70%', top: '10%', bottom: '15%' },
        xAxis: { type: 'category', data: hours, splitArea: { show: true }, axisLine: { show: false }, axisLabel: { color: textColor, fontSize: 8 } },
        yAxis: { type: 'category', data: weekDays, splitArea: { show: true }, axisLine: { show: false }, axisLabel: { color: textColor, fontSize: 10 } },
        visualMap: {
            min: 0, max: 10,
            calculable: true,
            orient: 'horizontal',
            left: 'center',
            bottom: '0%',
            inRange: { color: ['rgba(99, 102, 241, 0.05)', '#6366f1'] }
        },
        series: [{
            name: '违规',
            type: 'heatmap',
            data: data,
            label: { show: false },
            emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(0, 0, 0, 0.5)' } }
        }]
    });
  }
};

let chartTimer: any = null;

onMounted(() => {
  initCharts();
  const resizeHandler = () => {
    pieChart?.resize();
    lineChart?.resize();
    heatChart?.resize();
  };
  window.addEventListener('resize', resizeHandler);
  
  onUnmounted(() => {
    window.removeEventListener('resize', resizeHandler);
    if (chartTimer) clearTimeout(chartTimer);
    pieChart?.dispose();
    lineChart?.dispose();
    heatChart?.dispose();
  });
});

watch(internalActiveSubTab, () => {
  if (internalActiveSubTab.value === 'analysis') {
    if (chartTimer) clearTimeout(chartTimer);
    chartTimer = setTimeout(initCharts, 200);
  }
});

// --- Actions ---
const addViolation = () => {
  const tripId = newViolation.value.tripId || tripSearchQuery.value || `TRIP-${Math.floor(100000 + Math.random() * 900000)}`;
  events.value.unshift({
    id: `VIO-${Math.floor(10000 + Math.random() * 90000)}`,
    driver: newViolation.value.driver || '未知驾驶员',
    plate: newViolation.value.plate || '未知车牌',
    type: newViolation.value.type,
    level: 'medium',
    time: newViolation.value.startTime.replace('T', ' ').slice(0, 13) + ':00:00', // Format to YYYY-MM-DD HH:00:00
    duration: '0s',
    status: 'active',
    thumbnail: `https://picsum.photos/seed/added${Date.now()}/640/360`,
    confidence: 100,
    tripId: tripId
  });
  showAddModal.value = false;
  // Reset form
  newViolation.value = { 
    driver: '', 
    plate: '', 
    type: violationTypes[0],
    tripId: '',
    startTime: new Date().toISOString().slice(0, 16),
    endTime: new Date().toISOString().slice(0, 16),
  };
  tripSearchQuery.value = '';
};

const confirmDeleteEvent = (id: string) => {
  eventToDelete.value = id;
  showDeleteConfirm.value = true;
};

const deleteEvent = () => {
  if (eventToDelete.value) {
    events.value = events.value.filter(e => e.id !== eventToDelete.value);
    showDeleteConfirm.value = false;
    eventToDelete.value = null;
  }
};

const revokeViolation = (id: string) => {
  confirmDeleteEvent(id);
};

const approveCancellation = (id: string) => {
  events.value = events.value.filter(e => e.id !== id);
};

const batchApproveClaims = () => {
  events.value = events.value.filter(e => e.status !== 'pending_cancellation');
};

const openAppealDetail = (evt: ViolationEvent) => {
  selectedAppeal.value = evt;
  showAppealDetail.value = true;
};

const openGeneralDetail = (evt: ViolationEvent) => {
  selectedEvent.value = evt;
  showGeneralDetail.value = true;
};

const handleRejectAppeal = () => {
  if (selectedAppeal.value) {
    selectedAppeal.value.status = 'active'; // Move back to active list
    showRejectReasonModal.value = false;
    showAppealDetail.value = false;
    rejectionReason.value = '';
  }
};

const getLevelColor = (level: string) => {
  switch(level) {
    case 'critical': return 'text-rose-500 bg-rose-50 border-rose-100';
    case 'high': return 'text-orange-500 bg-orange-50 border-orange-100';
    case 'medium': return 'text-amber-500 bg-amber-50 border-amber-100';
    default: return 'text-blue-500 bg-blue-50 border-blue-100';
  }
};

</script>

<template>
  <div class="h-full flex flex-col space-y-6">
    <!-- Search & Filter Bar (Unified Container) -->
    <div v-if="internalActiveSubTab === 'manage'" :class="['p-2 rounded-[2.5rem] border flex flex-wrap items-center gap-2 mb-8 shadow-sm transition-all', 
       currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-white/5 border-white/5']">
       
       <!-- Search Box -->
       <div class="flex items-center gap-4 px-6 py-3 rounded-full flex-1 min-w-[300px]">
          <Search :size="16" class="opacity-30" />
          <input v-model="searchQuery" type="text" placeholder="检索 ID/行程号/驾驶员..." class="bg-transparent border-none text-xs font-black w-full focus:ring-0 outline-none" />
       </div>

       <div class="h-8 w-px bg-slate-200/50 mx-2 hidden xl:block"></div>

       <!-- Date Filter -->
       <div class="flex items-center gap-2 px-6 py-3 rounded-full hover:bg-slate-50 transition-colors group cursor-pointer">
          <Calendar :size="16" class="opacity-30 group-hover:text-blue-500" />
          <input v-model="filterDate" type="date" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer uppercase" />
       </div>

       <div class="h-8 w-px bg-slate-200/50 mx-2 hidden xl:block"></div>

       <!-- Type Filter -->
       <div class="flex items-center gap-2 px-6 py-3 rounded-full hover:bg-slate-50 transition-colors group cursor-pointer group">
          <Filter :size="16" class="opacity-30 group-hover:text-blue-500" />
          <select v-model="filterType" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[120px] appearance-none text-center">
             <option value="all">类型 (全部)</option>
             <option v-for="t in violationTypes" :key="t" :value="t">{{ t }}</option>
          </select>
       </div>

       <div class="h-8 w-px bg-slate-200/50 mx-2 hidden xl:block"></div>

       <!-- Level Filter -->
       <div class="flex items-center gap-2 px-6 py-3 rounded-full hover:bg-slate-50 transition-colors group cursor-pointer">
          <ShieldAlert :size="16" class="opacity-30 group-hover:text-blue-500" />
          <select v-model="filterLevel" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[100px] appearance-none text-center">
             <option value="all">等级 (全部)</option>
             <option v-for="(text, key) in levelMap" :key="key" :value="key">{{ text }}</option>
          </select>
       </div>

       <!-- Clear Filters Button -->
       <button @click="resetFilters" 
          class="p-4 bg-slate-100 text-slate-400 rounded-full hover:bg-rose-50 hover:text-rose-600 transition-all flex items-center justify-center">
          <FilterX :size="18" />
       </button>

       <button @click="showAddModal = true"
         class="flex items-center gap-2 px-10 py-4 bg-indigo-600 text-white rounded-full font-black text-[11px] uppercase tracking-widest hover:bg-indigo-500 active:scale-95 transition-all shadow-xl shadow-indigo-600/20 ml-auto">
         <Plus :size="18" /> 手动录入
       </button>
    </div>

    <!-- 1. ANALYSIS TAB -->
    <div v-if="internalActiveSubTab === 'analysis'" class="flex-1 overflow-y-auto no-scrollbar space-y-8 animate-fade-in pb-10">
      <!-- Total Stats Row -->
      <div class="grid grid-cols-1 md:grid-cols-4 gap-6">
        <div v-for="(stat, idx) in [
          { label: '今日违规', val: stats.day, icon: AlertCircle, color: 'text-indigo-600' },
          { label: '本月累计', val: stats.month, icon: HistoryIcon, color: 'text-indigo-600' },
          { label: '年度总量', val: stats.year, icon: TrendingUp, color: 'text-indigo-600' },
          { label: '待审申诉', val: stats.pending, icon: ClipboardList, color: 'text-rose-500', isAlert: true }
        ]" 
          :key="stat.label" 
          @click="stat.label === '待审申诉' ? internalActiveSubTab = 'requests' : null"
          :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden group cursor-pointer transition-all duration-500 hover:border-current flex flex-col justify-between h-36', 
            stat.isAlert ? 'bg-rose-50/50 border-rose-100' : themeClasses.surface, themeClasses.border]">
          
          <div class="relative z-10 flex justify-between items-start">
             <div class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40 leading-none">{{ stat.label }}</div>
             <ArrowRight v-if="stat.isAlert" :size="14" class="text-rose-400 group-hover:translate-x-1 transition-transform" />
          </div>

          <div class="relative z-10 flex items-baseline gap-6 mt-4">
            <span class="text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500" :class="stat.color">{{ stat.val }}</span>
            <span class="text-base font-black opacity-30">件</span>
          </div>

          <!-- Decorative Background Icon -->
          <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="stat.color">
             <component :is="stat.icon" :size="100" />
          </div>
        </div>
      </div>

      <!-- Top Row: Trend & Rankings -->
      <div class="grid grid-cols-1 xl:grid-cols-12 gap-8">
        <!-- Full Width Trend Chart (Span 8) -->
        <div :class="['xl:col-span-8 p-10 rounded-[3rem] border flex flex-col gap-8', themeClasses.surface, themeClasses.border]">
           <div class="flex items-center justify-between mb-8">
              <h3 class="text-xl font-black tracking-tight">违规及风险趋势走势</h3>
              <div class="flex gap-2 bg-black/5 p-1 rounded-xl">
                 <button v-for="g in ['day', 'week', 'month']" :key="g"
                    @click="trendGranularity = g as any; initCharts()"
                    :class="['px-6 py-2 rounded-lg text-[10px] font-black transition-all uppercase', 
                      trendGranularity === g ? 'bg-white shadow-xl text-indigo-600' : 'opacity-40 hover:opacity-100']">
                    {{ g }}
                 </button>
              </div>
           </div>
           <div ref="lineChartRef" class="w-full h-96"></div>
        </div>

        <!-- Rankings (Span 4) -->
        <div :class="['xl:col-span-4 p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
           <h3 class="text-xl font-black tracking-tight mb-8">高危驾驶员排行</h3>
           <div class="flex-1 flex flex-col gap-3 min-h-0">
              <div v-for="(driver, idx) in driverRanking" :key="driver.name" 
                class="flex-1 flex items-center justify-between px-6 rounded-2xl hover:shadow-xl hover:shadow-indigo-500/5 transition-all border cursor-pointer group min-h-[60px]"
                :class="[themeClasses.surface, themeClasses.border, 'hover:border-indigo-100']">
                 <div class="flex items-center gap-5">
                    <div class="w-10 h-10 rounded-xl bg-gradient-to-br from-indigo-500 to-purple-600 flex items-center justify-center text-white font-black text-xs shadow-lg shadow-indigo-500/20 group-hover:scale-105 transition-transform shrink-0">
                       {{ driver.name[0] }}
                    </div>
                    <div class="space-y-1">
                       <div class="text-[12px] font-black uppercase leading-none">{{ driver.name }}</div>
                       <div class="text-[8px] opacity-30 font-bold uppercase tracking-widest italic font-mono">{{ (70 + Math.random()*25).toFixed(1) }}pts</div>
                    </div>
                 </div>
                 <div class="text-right">
                    <div class="text-xl font-black tracking-tighter shrink-0">{{ driver.count }}</div>
                    <div class="text-[8px] opacity-20 font-black uppercase whitespace-nowrap">Events</div>
                 </div>
              </div>
           </div>
        </div>
      </div>

      <!-- Bottom Layout Group: Pie & Heatmap -->
      <div class="grid grid-cols-1 xl:grid-cols-12 gap-8">
        <!-- Pie Chart (Span 6) -->
        <div :class="['xl:col-span-6 p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
           <div class="flex items-center justify-between mb-8">
              <h3 class="text-xl font-black tracking-tight">违规风险结构构成</h3>
              <button class="p-2 bg-black/5 rounded-lg opacity-40 hover:opacity-100"><Download :size="14" /></button>
           </div>
           <div ref="pieChartRef" class="w-full h-96"></div>
           <div class="grid grid-cols-4 gap-2">
              <div v-for="(t, idx) in violationTypes" :key="t" 
                @click="filterType = t; internalActiveSubTab = 'manage'"
                class="flex items-center gap-2 px-2.5 py-2 rounded-xl bg-black/5 hover:bg-black/10 transition-colors cursor-pointer min-w-0">
                 <div class="w-1.5 h-1.5 rounded-full shrink-0" :style="{ backgroundColor: chartColors[idx % chartColors.length] }"></div>
                 <span class="text-[8px] font-black opacity-50 truncate">{{ t }}</span>
              </div>
           </div>
        </div>

        <!-- Heatmap (Span 6) -->
        <div :class="['xl:col-span-6 p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
           <div class="flex items-center justify-between mb-8">
              <h3 class="text-xl font-black tracking-tight">全天候风险时段分布</h3>
           </div>
           <div ref="heatChartRef" class="w-full h-full min-h-[400px]"></div>
        </div>
      </div>
    </div>

    <!-- 2. MANAGE TAB -->
    <div v-if="internalActiveSubTab === 'manage'" class="flex-1 flex flex-col gap-6 h-full overflow-hidden animate-fade-in relative">
       <!-- Left: List -->
       <div class="flex-1 flex flex-col h-full rounded-[2.5rem] border overflow-hidden shadow-sm" :class="[themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between px-10 py-6 border-b backdrop-blur-sm" :class="[themeClasses.border]">
             <div class="flex items-center gap-3">
                <span class="text-[11px] font-black uppercase tracking-widest text-slate-400">过滤搜索结果 ({{ filteredEvents.length }})</span>
             </div>
          </div>
          
          <div class="flex-1 overflow-y-auto no-scrollbar p-6 space-y-4">
             <div v-for="evt in paginatedEvents" :key="evt.id" 
                class="group p-6 rounded-[2rem] border hover:border-indigo-200 hover:shadow-xl hover:shadow-indigo-500/5 transition-all flex items-center gap-6 relative overflow-hidden"
                :class="[themeClasses.surface, themeClasses.border]">
                <div class="shrink-0 relative">
                   <img :src="evt.thumbnail" class="w-36 h-20 rounded-2xl object-cover shadow-lg group-hover:scale-105 transition-transform duration-500" />
                   <div :class="['absolute top-2 left-2 px-2 py-0.5 rounded text-[8px] font-black uppercase tracking-tighter border', getLevelColor(evt.level)]">
                      {{ levelMap[evt.level] }}
                   </div>
                </div>
                
                <div class="flex-1 min-w-[200px] max-w-[300px] pr-8 border-r border-slate-100/50">
                   <div class="flex items-center gap-3 mb-2">
                      <h5 class="text-sm font-black tracking-tight truncate">{{ evt.type }}</h5>
                   </div>
                   
                   <div class="flex flex-wrap items-center gap-3 text-slate-500">
                      <div class="flex items-center gap-1.5 text-[10px] font-bold">
                         <User :size="12" class="opacity-30" /> {{ evt.driver }}
                      </div>
                      <div class="flex items-center gap-1.5 text-[10px] font-bold">
                         <Navigation :size="12" class="opacity-30" /> {{ evt.plate }}
                      </div>
                   </div>
                </div>

                <div class="flex-1 min-w-0 pr-8 flex items-center gap-8 text-slate-500">
                   <div class="flex items-center gap-1.5 text-[10px] font-bold px-3 py-1 rounded-full border" :class="[themeClasses.border]">
                      <ShieldAlert :size="12" class="opacity-30" /> 编号: {{ evt.id }}
                   </div>
                   <div class="flex items-center gap-1.5 text-[10px] font-bold px-3 py-1 rounded-full border" :class="[themeClasses.border]">
                      <Clock :size="12" class="opacity-30" /> {{ evt.time.split(':')[0] }}时
                   </div>
                   <div class="flex items-center gap-1.5 text-[10px] font-bold px-3 py-1 rounded-full border" :class="[themeClasses.border]">
                      <HistoryIcon :size="12" class="opacity-30" /> 行程: {{ evt.tripId.split('-')[1] || evt.tripId }}
                   </div>
                </div>
                
                <div class="flex gap-2">
                   <button @click.stop="openGeneralDetail(evt)" class="p-3.5 rounded-2xl hover:text-indigo-600 border transition-all" :class="[themeClasses.surface, themeClasses.border, 'text-slate-400']">
                      <Eye :size="18" />
                   </button>
                   <button @click.stop="confirmDeleteEvent(evt.id)" class="p-3.5 rounded-2xl hover:bg-rose-50 hover:text-rose-600 border transition-all" :class="[themeClasses.surface, themeClasses.border, 'text-slate-400']">
                      <Trash2 :size="18" />
                   </button>
                </div>
             </div>
          </div>

          <!-- Compact Pagination Control -->
          <div class="px-10 py-5 backdrop-blur-xl border-t flex items-center justify-between" :class="[themeClasses.border]">
             <div class="flex items-center gap-4">
                <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">总计 {{ filteredEvents.length }} 条记录</span>
             </div>
             <div class="flex gap-2">
                <button @click="currentPage--" :disabled="currentPage === 1" 
                   class="p-4 rounded-2xl border disabled:opacity-20 hover:bg-black/5 transition-all"
                   :class="[themeClasses.surface, themeClasses.border]">
                   <ArrowLeft :size="16" />
                </button>
                <div class="flex gap-1">
                   <button v-for="p in [
                      Math.max(1, Math.min(currentPage, totalPages - 2)),
                      Math.max(2, Math.min(currentPage + 1, totalPages - 1)),
                      Math.max(3, Math.min(currentPage + 2, totalPages))
                   ].filter((val, idx, self) => self.indexOf(val) === idx && val <= totalPages)" :key="p" @click="currentPage = p"
                      :class="['w-12 h-12 rounded-2xl font-black text-xs transition-all border', currentPage === p ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/20' : themeClasses.surface, themeClasses.border, currentPage !== p ? 'hover:bg-black/5' : '']">
                      {{ p }}
                   </button>
                </div>
                <button @click="currentPage++" :disabled="currentPage === totalPages" 
                   class="p-4 rounded-2xl border disabled:opacity-20 hover:bg-black/5 transition-all"
                   :class="[themeClasses.surface, themeClasses.border]">
                   <ArrowRight :size="16" />
                </button>
             </div>
          </div>
       </div>
    </div>

    <!-- 3. REQUESTS TAB -->
    <div v-if="internalActiveSubTab === 'requests'" class="flex-1 animate-fade-in flex flex-col h-full overflow-hidden">
       <div v-if="filteredEvents.length === 0" class="flex flex-col items-center justify-center py-40 opacity-20">
          <CheckCircle2 :size="100" class="mb-6" stroke-width="1" />
          <p class="text-xl font-black uppercase tracking-[0.5em]">所有撤销申请已处理完毕</p>
       </div>
       
       <div v-else class="flex-1 flex flex-col h-full rounded-[2.5rem] border overflow-hidden shadow-sm" :class="[themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between px-10 py-6 border-b backdrop-blur-sm" :class="[themeClasses.border]">
             <div class="flex items-center gap-3">
                <span class="text-[11px] font-black uppercase tracking-widest text-slate-400">待处理撤销申请 ({{ filteredEvents.length }})</span>
             </div>
             <button @click="batchApproveClaims" class="flex items-center gap-2 px-6 py-3 bg-indigo-600 text-white rounded-full font-black text-[10px] uppercase tracking-widest hover:bg-indigo-500 active:scale-95 transition-all shadow-xl shadow-indigo-600/20">
                <CheckCircle2 :size="14" /> 一键通过
             </button>
          </div>

          <div class="flex-1 overflow-y-auto no-scrollbar p-6 space-y-4">
             <div v-for="evt in filteredEvents" :key="evt.id" 
                @click="openAppealDetail(evt)"
                class="group p-6 rounded-[2rem] border hover:border-indigo-200 hover:shadow-xl hover:shadow-indigo-500/5 transition-all flex items-center gap-6 relative overflow-hidden cursor-pointer"
                :class="[themeClasses.surface, themeClasses.border]">
                <div class="shrink-0 relative">
                   <img :src="evt.thumbnail" class="w-36 h-20 rounded-2xl object-cover shadow-lg group-hover:scale-105 transition-transform duration-500" />
                   <div :class="['absolute top-2 left-2 px-2 py-0.5 rounded text-[8px] font-black uppercase tracking-tighter border', getLevelColor(evt.level)]">
                      {{ levelMap[evt.level] }}
                   </div>
                </div>
                
                <div class="flex-1 min-w-[200px] max-w-[300px] pr-8 border-r border-slate-100/50">
                   <div class="flex items-center gap-3 mb-2">
                      <h5 class="text-sm font-black tracking-tight truncate">{{ evt.type }}</h5>
                   </div>
                   
                   <div class="flex flex-wrap items-center gap-3 text-slate-500">
                      <div class="flex items-center gap-1.5 text-[10px] font-bold">
                         <User :size="12" class="opacity-30" /> {{ evt.driver }}
                      </div>
                      <div class="flex items-center gap-1.5 text-[10px] font-bold">
                         <Navigation :size="12" class="opacity-30" /> {{ evt.plate }}
                      </div>
                   </div>
                </div>

                <div class="flex-1 min-w-0 pr-8 flex items-center gap-8">
                   <div class="flex flex-col gap-1">
                      <span class="text-[9px] font-black opacity-30 uppercase tracking-widest">申请原因</span>
                      <span class="text-[11px] font-bold text-rose-500 italic">测距感应偏差，需人工复核...</span>
                   </div>
                   <div class="flex flex-col gap-1 ml-auto">
                      <div class="flex items-center gap-1.5 p-2 bg-amber-50 text-amber-600 rounded-xl border border-amber-100">
                         <Timer :size="12" class="animate-pulse" />
                         <span class="text-[10px] font-black uppercase">24H 内截止</span>
                      </div>
                   </div>
                </div>
                
                <div class="flex gap-2" @click.stop>
                   <button @click="openAppealDetail(evt)" class="px-6 py-3.5 rounded-2xl hover:bg-rose-50 hover:text-rose-600 border transition-all font-black text-[10px] uppercase tracking-widest"
                      :class="[themeClasses.surface, themeClasses.border, 'text-slate-400']">
                      详情 & 驳回
                   </button>
                   <button @click="approveCancellation(evt.id)" class="px-6 py-3.5 bg-indigo-600 text-white rounded-2xl hover:scale-105 active:scale-95 transition-all shadow-lg shadow-indigo-600/20 font-black text-[10px] uppercase tracking-widest">
                      通过
                   </button>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- Add Modal -->
    <div v-if="showAddModal" class="fixed inset-0 z-50 flex items-center justify-center p-6 bg-black/40 backdrop-blur-md animate-fade-in text-slate-800" :class="currentTheme !== 'snow' ? 'text-white' : ''">
       <div class="w-full max-w-[1000px] rounded-[3rem] border shadow-2xl p-12 space-y-10 relative" :class="[themeClasses.surface, themeClasses.border]">
          <button @click="showAddModal = false" class="absolute top-8 right-8 p-3 rounded-full hover:bg-black/5 transition-all text-slate-400"><X :size="20" /></button>
          
          <div class="space-y-2 text-center">
             <h3 class="text-3xl font-black italic tracking-tighter">手动录入违规记录</h3>
             <p class="text-[10px] font-black uppercase tracking-[0.3em] opacity-30">Manual Violation Entry & Verification</p>
          </div>

          <div class="grid grid-cols-1 lg:grid-cols-2 gap-12 text-left">
             <div class="space-y-8">
                <div class="grid grid-cols-2 gap-6">
                   <div class="group space-y-2 relative">
                      <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">选择行程获取信息</label>
                      <div class="relative">
                         <input v-model="tripSearchQuery" @focus="showTripDropdown = true" type="text" placeholder="输入行程号或驾驶员..." class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']" />
                         <div v-if="showTripDropdown && filteredTrips.length" class="absolute top-full left-0 right-0 mt-2 bg-white border border-slate-100 rounded-2xl p-2 shadow-2xl z-[60] max-h-48 overflow-y-auto no-scrollbar">
                            <div v-for="t in filteredTrips" :key="t.id" @click="selectTrip(t)" class="p-4 hover:bg-slate-50 rounded-xl cursor-pointer flex justify-between items-center transition-colors">
                               <div class="flex flex-col">
                                  <span class="text-xs font-black text-slate-900">{{ t.id }}</span>
                                  <span class="text-[10px] opacity-40 font-bold text-slate-600">{{ t.driver }} - {{ t.plate }}</span>
                               </div>
                               <ChevronRight :size="14" class="opacity-20 text-slate-400" />
                            </div>
                         </div>
                      </div>
                   </div>
                   <div class="group space-y-2">
                       <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">违规类型</label>
                       <select v-model="newViolation.type" class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all appearance-none cursor-pointer shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']">
                          <option v-for="t in violationTypes" :key="t" :value="t">{{ t }}</option>
                       </select>
                   </div>
                </div>

                <div class="grid grid-cols-2 gap-6">
                   <div class="group space-y-2">
                      <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">驾驶员姓名 / 工号</label>
                      <input v-model="newViolation.driver" type="text" placeholder="例: 张伟 (EMP081)" class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']" />
                   </div>
                   <div class="group space-y-2">
                      <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">车牌号</label>
                      <input v-model="newViolation.plate" type="text" placeholder="例: 沪A·8K102" class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all uppercase shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']" />
                   </div>
                </div>
                
                <div class="grid grid-cols-2 gap-6">
                   <div class="group space-y-2">
                      <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">违规开始时间</label>
                      <input v-model="newViolation.startTime" type="datetime-local" class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']" />
                   </div>
                   <div class="group space-y-2">
                      <label class="text-[10px] font-black uppercase tracking-widest opacity-30 px-2">违规结束时间</label>
                      <input v-model="newViolation.endTime" type="datetime-local" class="w-full border-none rounded-2xl px-6 py-4 text-sm font-bold focus:ring-4 focus:ring-indigo-500/10 transition-all shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-100/50' : 'bg-white/5']" />
                   </div>
                </div>
                
                <div class="pt-4">
                   <button @click="addViolation" class="w-full py-5 bg-indigo-600 text-white rounded-2xl font-black text-xs uppercase tracking-widest shadow-xl shadow-indigo-600/20 hover:bg-indigo-500 transition-all">
                      确认录入并归档系统
                   </button>
                </div>
             </div>

             <!-- Video Side -->
             <div class="space-y-6">
                <div class="flex items-center justify-between px-2">
                   <label class="text-[10px] font-black uppercase tracking-widest opacity-30">行程录像辅助核验</label>
                   <div v-if="newViolation.tripId" class="flex items-center gap-2">
                      <div class="w-2 h-2 rounded-full bg-green-500 animate-pulse"></div>
                      <span class="text-[10px] font-black text-green-600 uppercase tracking-widest">已同步回传</span>
                   </div>
                </div>
                
                <div class="bg-black rounded-[2.5rem] aspect-video overflow-hidden relative group">
                   <template v-if="newViolation.tripId">
                      <video autoplay loop muted playsinline class="w-full h-full object-cover opacity-80">
                         <source src="https://assets.mixkit.co/videos/preview/mixkit-car-driving-through-the-streets-of-a-metropolis-at-night-21508-large.mp4" type="video/mp4">
                      </video>
                      <div class="absolute bottom-6 right-6 flex items-center gap-3">
                         <div class="px-4 py-2 bg-black/40 backdrop-blur-md rounded-full text-[10px] font-black text-white uppercase tracking-widest border border-white/10">Live Trip Feed</div>
                      </div>
                   </template>
                   <div v-else class="absolute inset-0 flex flex-col items-center justify-center gap-4 text-slate-700">
                      <div class="w-16 h-16 rounded-full border-2 border-slate-800 flex items-center justify-center">
                         <Play :size="24" />
                      </div>
                      <span class="text-[10px] font-black uppercase tracking-widest opacity-50 text-white">输入行程号自动载入录像</span>
                   </div>
                </div>
                
                <div class="p-6 rounded-3xl border" :class="[currentTheme === 'snow' ? 'bg-slate-50 border-slate-100' : 'bg-white/5 border-white/5']">
                   <p class="text-[11px] font-medium text-slate-400 leading-relaxed italic">
                      * 根据行业隐私协议，行程录像仅保留 48 小时。系统已为您自动抓取该时间戳前后的原始数据，请在录入前完成二次核实。
                   </p>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- Delete Confirmation Modal -->
    <div v-if="showDeleteConfirm" class="fixed inset-0 z-[100] flex items-center justify-center p-6 bg-black/60 backdrop-blur-sm">
       <div class="w-full max-w-sm rounded-[2rem] p-8 border shadow-2xl text-center space-y-6" :class="[themeClasses.surface, themeClasses.border]">
          <div class="w-16 h-16 rounded-full bg-rose-50 text-rose-500 flex items-center justify-center mx-auto shadow-lg shadow-rose-500/10">
             <Trash2 :size="28" />
          </div>
          <div class="space-y-2">
             <h4 class="text-xl font-black italic tracking-tight">确认删除记录?</h4>
             <p class="text-[11px] font-bold text-slate-400 leading-relaxed uppercase tracking-widest">此操作不可撤销，违规记录将从系统中永久移除。</p>
          </div>
          <div class="flex gap-4">
             <button @click="showDeleteConfirm = false" class="flex-1 py-4 rounded-xl font-black text-[10px] uppercase tracking-widest border border-slate-200 hover:bg-slate-50 transition-all">取消</button>
             <button @click="deleteEvent" class="flex-1 py-4 bg-rose-500 text-white rounded-xl font-black text-[10px] uppercase tracking-widest hover:bg-rose-600 transition-all shadow-lg shadow-rose-500/20">确认删除</button>
          </div>
       </div>
    </div>

    <!-- General Detail Modal -->
    <div v-if="showGeneralDetail && selectedEvent" class="fixed inset-0 z-50 flex items-center justify-center p-6 bg-black/40 backdrop-blur-md">
       <div class="w-full max-w-3xl rounded-[3rem] border shadow-2xl p-10 space-y-8 relative overflow-hidden" :class="[themeClasses.surface, themeClasses.border]">
          <button @click="showGeneralDetail = false" class="absolute top-8 right-8 p-3 rounded-full hover:bg-black/5 transition-all text-slate-400"><X :size="20" /></button>
          
          <div class="flex items-center gap-6 border-b pb-8" :class="[themeClasses.border]">
             <div class="w-16 h-16 rounded-2xl bg-indigo-600 flex items-center justify-center text-white shadow-xl shadow-indigo-600/20">
                <FileSearch :size="28" />
             </div>
             <div>
                <h3 class="text-2xl font-black italic tracking-tighter">违规记录详情查阅</h3>
                <p class="text-[10px] font-black uppercase tracking-[0.2em] opacity-30 mt-1">Incident Evidence & Telemetry</p>
             </div>
          </div>

          <div class="grid grid-cols-2 gap-10">
             <div class="space-y-4">
              <div v-for="(val, label) in {
                '违规编号': selectedEvent.id,
                '驾驶员': selectedEvent.driver,
                '行程号': selectedEvent.tripId,
                '违规类型': selectedEvent.type,
                '发生时间': selectedEvent.time,
                '风险等级': levelMap[selectedEvent.level],
                '当前状态': selectedEvent.status === 'active' ? '已入库' : '核准撤销'
              }" :key="label" class="flex justify-between items-center py-2 border-b border-dashed" :class="[themeClasses.border]">
                <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">{{ label }}</span>
                <span class="text-xs font-black">{{ val }}</span>
              </div>
            </div>

             <!-- Evidence Section -->
             <div class="space-y-4">
                <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">录像证据复核</span>
                <div class="bg-black rounded-3xl aspect-video overflow-hidden relative group">
                   <video autoplay loop muted playsinline class="w-full h-full object-cover">
                      <source src="https://assets.mixkit.co/videos/preview/mixkit-car-driving-through-the-streets-of-a-metropolis-at-night-21508-large.mp4" type="video/mp4">
                   </video>
                </div>
                <button class="w-full py-4 rounded-xl border font-black text-[10px] uppercase tracking-widest hover:bg-black/5 transition-all flex items-center justify-center gap-2">
                   <Download :size="14" /> 下载原始录像
                </button>
             </div>
          </div>
       </div>
    </div>
    <div v-if="showAppealDetail && selectedAppeal" class="fixed inset-0 z-50 flex items-center justify-center p-6 bg-black/40 backdrop-blur-md">
       <div class="w-full max-w-3xl rounded-[3rem] border shadow-2xl p-10 space-y-8 relative overflow-hidden" :class="[themeClasses.surface, themeClasses.border]">
          <button @click="showAppealDetail = false" class="absolute top-8 right-8 p-3 rounded-full hover:bg-black/5 transition-all text-slate-400"><X :size="20" /></button>
          
          <div class="flex items-center gap-6 border-b pb-8" :class="[themeClasses.border]">
             <div class="w-16 h-16 rounded-2xl bg-indigo-600 flex items-center justify-center text-white shadow-xl shadow-indigo-600/20">
                <ClipboardList :size="28" />
             </div>
             <div>
                <h3 class="text-2xl font-black italic tracking-tighter">申诉详情复核</h3>
                <p class="text-[10px] font-black uppercase tracking-[0.2em] opacity-30 mt-1">Appeal Review & Final Decision</p>
             </div>
             <div class="ml-auto flex items-center gap-3">
                <span class="text-[10px] font-black uppercase px-3 py-1 bg-amber-50 text-amber-600 rounded-full border border-amber-100 italic tracking-widest shadow-sm">待审 (Pending)</span>
             </div>
          </div>

          <div class="space-y-8">
             <div class="grid grid-cols-2 gap-10">
                <div class="space-y-6">
                   <!-- Info Section -->
                   <div class="space-y-4">
                      <div v-for="(val, label) in {
                         '驾驶员': selectedAppeal.driver,
                         '行程号': selectedAppeal.tripId,
                         '违规类型': selectedAppeal.type,
                         '发生时间': selectedAppeal.time,
                         '违规分值': '12 pts'
                      }" :key="label" class="flex justify-between items-center py-2 border-b border-dashed" :class="[themeClasses.border]">
                         <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">{{ label }}</span>
                         <span class="text-xs font-black">{{ val }}</span>
                      </div>
                   </div>
                </div>

                <!-- Evidence Section -->
                <div class="space-y-4">
                   <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">录像证据库 (EV-VIDEO#4491)</span>
                   <div class="bg-black rounded-3xl aspect-video overflow-hidden relative group">
                      <video autoplay loop muted playsinline class="w-full h-full object-cover">
                         <source src="https://assets.mixkit.co/videos/preview/mixkit-car-driving-through-the-streets-of-a-metropolis-at-night-21508-large.mp4" type="video/mp4">
                      </video>
                      <div class="absolute top-4 right-4 flex items-center gap-2">
                         <div class="w-2.5 h-2.5 rounded-full bg-rose-500 animate-pulse"></div>
                         <span class="text-[10px] font-black text-rose-500 uppercase tracking-widest bg-black/40 px-2 py-1 rounded backdrop-blur-md">Violation detected</span>
                      </div>
                   </div>
                </div>
             </div>

             <!-- Expandable Appeal Reason -->
             <div class="relative transition-all duration-500 ease-in-out" :class="isReasonExpanded ? 'z-[60] scale-[1.02]' : ''">
                <div @click="isReasonExpanded = !isReasonExpanded" 
                   class="p-8 rounded-[2.5rem] bg-rose-50 border border-rose-100 space-y-4 cursor-pointer hover:shadow-2xl hover:shadow-rose-500/10 transition-all group overflow-hidden relative"
                   :class="isReasonExpanded ? 'min-h-[250px]' : ''">
                   
                   <div class="flex items-center justify-between">
                      <div class="flex items-center gap-3">
                         <div class="p-2 bg-rose-100 rounded-lg text-rose-500"><ClipboardList :size="16" /></div>
                         <span class="text-[10px] font-black text-rose-400 uppercase tracking-widest">驾驶员陈述申诉理由 (DRIVER APPEAL STATEMENT)</span>
                      </div>
                      <div class="p-2 rounded-full hover:bg-rose-100 transition-colors">
                         <Maximize2 v-if="!isReasonExpanded" :size="14" class="text-rose-400" />
                         <ArrowLeft v-else :size="14" class="text-rose-400 rotate-90" />
                      </div>
                   </div>
                   
                   <div class="relative">
                      <p class="text-sm font-bold text-rose-600 leading-relaxed italic" :class="!isReasonExpanded ? 'line-clamp-2' : ''">
                         "当时正在调整后视镜，并未看手机。测距传感器可能受到了反光干扰，请人工确认视频画面。当时车辆正处于沪闵高架下口，环境光线复杂，AI识别可能存在误判。此外，我当时的视线一直保持在前方路况，只是偶尔扫视仪表盘和后视镜，属于正常安全检查动作，希望能撤回本次分数扣除，以免影响月度全勤奖..."
                      </p>
                      <div v-if="!isReasonExpanded" class="absolute bottom-0 left-0 right-0 h-8 bg-gradient-to-t from-rose-50 to-transparent"></div>
                   </div>

                   <div v-if="isReasonExpanded" class="pt-6 border-t border-rose-100 mt-4 flex items-center justify-between">
                      <div class="flex items-center gap-6">
                         <div class="flex flex-col">
                            <span class="text-[9px] font-black text-rose-300 uppercase tracking-widest">提交时间</span>
                            <span class="text-[10px] font-bold text-rose-500">2026-04-24 14:22:10</span>
                         </div>
                         <div class="flex flex-col">
                            <span class="text-[9px] font-black text-rose-300 uppercase tracking-widest">设备型号</span>
                            <span class="text-[10px] font-bold text-rose-500">DMS-PRO-GEN2</span>
                         </div>
                      </div>
                      <button class="px-6 py-2 bg-rose-100 text-rose-600 rounded-full font-black text-[9px] uppercase tracking-widest hover:bg-rose-200 transition-all">下载陈述副本</button>
                   </div>
                </div>
                
                <!-- Backdrop for expansion -->
                <div v-if="isReasonExpanded" @click="isReasonExpanded = false" class="fixed inset-0 bg-black/20 backdrop-blur-sm -z-10 animate-fade-in"></div>
             </div>
          </div>

          <!-- Actions -->
          <div class="flex gap-4 pt-6 border-t" :class="[themeClasses.border]">
             <button @click="showRejectReasonModal = true" class="flex-1 py-5 rounded-2xl border font-black text-[11px] uppercase tracking-widest hover:bg-rose-50 hover:text-rose-600 transition-all">驳回申诉 (Reject)</button>
             <button @click="approveCancellation(selectedAppeal.id); showAppealDetail = false" class="flex-[2] py-5 bg-indigo-600 text-white rounded-2xl font-black text-[11px] uppercase tracking-widest shadow-xl shadow-indigo-600/20 hover:scale-[1.02] active:scale-95 transition-all">核准撤销记录 (Approve)</button>
          </div>
       </div>
    </div>

    <!-- Rejection Reason Modal -->
    <div v-if="showRejectReasonModal" class="fixed inset-0 z-[110] flex items-center justify-center p-6 bg-black/60 backdrop-blur-sm">
       <div class="w-full max-w-md rounded-[2.5rem] p-10 border shadow-2xl space-y-8 animate-fade-in" :class="[themeClasses.surface, themeClasses.border]">
          <div class="space-y-2">
             <h4 class="text-xl font-black italic tracking-tighter text-rose-600">填写驳回理由</h4>
             <p class="text-[10px] font-bold text-slate-400 uppercase tracking-widest">请告知驾驶员具体的判定依据</p>
          </div>
          <div class="space-y-3">
             <textarea v-model="rejectionReason" rows="4" placeholder="例: 经人工核实，视频 02:44 处存在明显的看手机行为，不予撤销..." 
                class="w-full border-none rounded-2xl px-6 py-4 text-xs font-bold focus:ring-4 focus:ring-rose-500/10 transition-all shadow-inner" :class="[currentTheme === 'snow' ? 'bg-slate-50' : 'bg-white/5']"></textarea>
          </div>
          <div class="flex gap-4">
             <button @click="showRejectReasonModal = false" class="flex-1 py-4 rounded-xl font-black text-[10px] uppercase tracking-widest border border-slate-200 hover:bg-slate-50 transition-all">返回修改</button>
             <button @click="handleRejectAppeal" class="flex-1 py-4 bg-indigo-600 text-white rounded-xl font-black text-[10px] uppercase tracking-widest hover:bg-indigo-700 transition-all shadow-lg shadow-indigo-600/20">确认驳回</button>
          </div>
       </div>
    </div>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.animate-fade-in { animation: fadeIn 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: translateY(0); } }

.no-scrollbar::-webkit-scrollbar { display: none; }
.no-scrollbar { -ms-overflow-style: none; scrollbar-width: none; }

select {
  -webkit-appearance: none;
  background-image: url("data:image/svg+xml;charset=UTF-8,%3csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='rgba(0,0,0,0.3)' stroke-width='3' stroke-linecap='round' stroke-linejoin='round'%3e%3cpolyline points='6 9 12 15 18 9'%3e%3c/polyline%3e%3c/svg%3e");
  background-repeat: no-repeat;
  background-position: right 1rem center;
  background-size: 0.8rem;
  padding-right: 2.5rem;
}
</style>
