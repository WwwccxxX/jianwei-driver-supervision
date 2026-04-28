<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick, computed, watch } from 'vue';
import { 
  ShieldAlert, Clock, AlertCircle, 
  MessageSquare, Send, CheckCircle2,
  TrendingUp, BarChart3 as BarIcon, PieChart as PieIcon,
  Calendar, Activity, User, Navigation, Eye, 
  ArrowLeft, ArrowRight, ChevronDown, ListFilter,
  Search, FilterX, Download, FileSearch, X, Timer
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme } = useTheme();

// --- Stats Data ---
const violationStats = [
  { label: '待处理违规', value: '3', unit: '件', color: 'text-rose-500', icon: ShieldAlert, trend: '需尽快处理' },
  { label: '违规总数', value: '42', unit: '件', color: 'text-indigo-600', icon: Activity, trend: '+2 本月' },
  { label: '本周违规数', value: '12', unit: '件', color: 'text-amber-500', icon: Calendar, trend: '-15% 同比' },
  { label: '本日违规数', value: '2', unit: '件', color: 'text-rose-600', icon: AlertCircle, trend: '持平' },
];

const violations = ref([
  { id: 'VIO-1025', type: '疲劳驾驶 (轻微)', time: '2026-04-25 14:22', location: 'G15沈海高速', status: '待审核', severity: 'medium', plate: '沪A·DRV99', tripId: 'TRIP-8820', thumbnail: 'https://picsum.photos/seed/v1/640/360' },
  { id: 'VIO-1020', type: '疲劳驾驶 (严重)', time: '2026-04-20 09:15', location: '南京绕城高速', status: '已生效', severity: 'high', plate: '沪A·DRV99', tripId: 'TRIP-7712', thumbnail: 'https://picsum.photos/seed/v2/640/360' },
  { id: 'VIO-1018', type: '分心驾驶 (吸烟)', time: '2026-04-18 16:45', location: '市区中环路', status: '已撤销', severity: 'low', plate: '沪A·DRV99', tripId: 'TRIP-6605', thumbnail: 'https://picsum.photos/seed/v3/640/360' },
  { id: 'VIO-1015', type: '超速行驶', time: '2026-04-15 10:30', location: '外环高速', status: '已生效', severity: 'medium', plate: '沪A·DRV99', tripId: 'TRIP-5540', thumbnail: 'https://picsum.photos/seed/v4/640/360' },
]);

const trendChartRef = ref<HTMLElement | null>(null);
const typeChartRef = ref<HTMLElement | null>(null);

const chartInstances: echarts.ECharts[] = [];

const disposeCharts = () => {
  chartInstances.splice(0).forEach(chart => chart.dispose());
};

const initCharts = async () => {
  await nextTick();
  if (props.activeSubTab !== 'overview') return;
  disposeCharts();

  const isDark = currentTheme.value !== 'snow';
  const textColor = isDark ? 'rgba(255,255,255,0.45)' : 'rgba(15,23,42,0.5)';
  const gridColor = isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)';

  if (trendChartRef.value) {
    const chart = echarts.init(trendChartRef.value);
    chartInstances.push(chart);
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: { trigger: 'axis', backgroundColor: '#111', textStyle: { color: '#fff' } },
      grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
      xAxis: { type: 'category', data: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'], axisLine: { show: false }, axisLabel: { color: textColor } },
      yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: gridColor } }, axisLabel: { color: textColor } },
      series: [{
        name: '违规次数',
        data: [2, 1, 4, 3, 2, 5, 2],
        type: 'line',
        smooth: true,
        areaStyle: { opacity: 0.1 },
        itemStyle: { color: '#f43f5e' }
      }]
    });
  }

  if (typeChartRef.value) {
    const chart = echarts.init(typeChartRef.value);
    chartInstances.push(chart);
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie',
        radius: ['50%', '80%'],
        avoidLabelOverlap: false,
        itemStyle: { borderRadius: 10, borderColor: isDark ? '#0A192F' : '#fff', borderWidth: 2 },
        label: { show: false },
        data: [
          { value: 15, name: '疲劳驾驶' },
          { value: 10, name: '分心驾驶' },
          { value: 8, name: '超速行驶' },
          { value: 9, name: '急转弯/急刹' }
        ],
        color: ['#f43f5e', '#f59e0b', '#3b82f6', '#10b981']
      }]
    });
  }
};

onMounted(() => {
  if (props.activeSubTab === 'overview') {
    initCharts();
  }

  const resizeHandler = () => {
    chartInstances.forEach(chart => chart.resize());
  };
  window.addEventListener('resize', resizeHandler);

  onUnmounted(() => {
    window.removeEventListener('resize', resizeHandler);
    disposeCharts();
  });
});

watch(() => props.activeSubTab, (tab) => {
  if (tab === 'overview') {
    initCharts();
  } else {
    disposeCharts();
  }
});

// --- Appeal Logic ---
const selectedViolation = ref<any>(null);
const showViolationDetail = ref(false);

const openViolationDetail = (violation: any) => {
  selectedViolation.value = violation;
  showViolationDetail.value = true;
};

const approveViolationReview = (id: string) => {
  violations.value = violations.value.filter(v => v.id !== id);
  if (selectedViolation.value?.id === id) {
    showViolationDetail.value = false;
    selectedViolation.value = null;
  }
};

const appealForm = ref({
  violationId: '',
  reason: '',
  attachments: []
});

const submitAppeal = () => {
  alert('申诉已提交，请等待审核');
};

// --- Filters & Searching ---
const searchQuery = ref('');
const filterType = ref('all');
const filterLevel = ref('all');
const filterDate = ref('');

const violationTypes = [
  '疲劳驾驶 (轻微)', '疲劳驾驶 (严重)', 
  '分心驾驶 (吸烟)', '超速行驶'
];

const resetFilters = () => {
  searchQuery.value = '';
  filterType.value = 'all';
  filterLevel.value = 'all';
  filterDate.value = '';
};

const filteredViolations = computed(() => {
  const q = searchQuery.value.toLowerCase();
  return violations.value.filter(e => {
    if (e.status === '已撤销') return false;
    const matchesSearch = e.id.toLowerCase().includes(q) || e.tripId.toLowerCase().includes(q) || e.type.toLowerCase().includes(q);
    const matchesType = filterType.value === 'all' || e.type.includes(filterType.value);
    const matchesLevel = filterLevel.value === 'all' || e.severity === filterLevel.value;
    const matchesDate = !filterDate.value || e.time.startsWith(filterDate.value);
    return matchesSearch && matchesType && matchesLevel && matchesDate;
  });
});

const getLevelColor = (level: string) => {
  switch(level) {
    case 'high': return 'text-rose-500 bg-rose-50 border-rose-100';
    case 'medium': return 'text-amber-500 bg-amber-50 border-amber-100';
    default: return 'text-blue-500 bg-blue-50 border-blue-100';
  }
};

const paginatedViolations = computed(() => filteredViolations.value);
</script>

<template>
  <div class="space-y-10 pb-12">
    <!-- 1. OVERVIEW TAB -->
    <div v-if="activeSubTab === 'overview'" class="space-y-10 animate-fade-in relative">
      <!-- Top Cards -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div v-for="s in violationStats" :key="s.label" 
          :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between relative z-10">
            <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ s.label }}</span>
            <div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border', themeClasses.item, themeClasses.border]">
              {{ s.trend }}
            </div>
          </div>
          <div class="flex items-baseline gap-6 mt-4 relative z-10">
            <span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', s.color]">{{ s.value }}</span>
            <span class="text-base font-black opacity-30">{{ s.unit }}</span>
          </div>
          <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="s.color">
            <component :is="s.icon" :size="100" />
          </div>
        </div>
      </div>

      <!-- Analysis Charts -->
      <div class="grid grid-cols-1 lg:grid-cols-12 gap-8">
        <div :class="['lg:col-span-8 p-10 rounded-[3rem] border flex flex-col h-[500px]', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between mb-12">
             <div>
                <h3 class="text-xl font-black tracking-tight uppercase">违规趋势监测</h3>
                <p class="text-[10px] opacity-20 font-black uppercase tracking-[0.2em] mt-1">Temporal Behavior Violation matrix</p>
             </div>
             <div class="p-3 rounded-2xl bg-black/5 opacity-40">
                <TrendingUp :size="20" />
             </div>
          </div>
          <div ref="trendChartRef" class="flex-1"></div>
        </div>
        <div :class="['lg:col-span-4 p-10 rounded-[3rem] border flex flex-col h-[500px]', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between mb-12">
             <h3 class="text-xl font-black tracking-tight uppercase">违规构成</h3>
             <PieIcon :size="20" class="opacity-30" />
          </div>
          <div ref="typeChartRef" class="flex-1"></div>
          <div class="space-y-4 mt-8">
             <div v-for="(val, label) in { '疲劳': '35%', '分心': '25%', '超速': '20%', '其他': '20%' }" :key="label" class="flex items-center justify-between">
                <span class="text-[10px] font-black uppercase opacity-40">{{ label }}</span>
                <span class="text-sm font-black">{{ val }}</span>
             </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 2. RECORDS TAB (Query Page) -->
    <div v-if="activeSubTab === 'records'" class="flex-1 flex flex-col gap-6 animate-fade-in relative">
       <!-- Filter Bar (Admin Style) -->
       <div :class="['p-2 rounded-[2.5rem] border flex flex-wrap items-center gap-2 mb-4 shadow-sm transition-all', 
          currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-white/5 border-white/5']">
          
          <!-- Search Box -->
          <div class="flex items-center gap-4 px-6 py-3 rounded-full flex-1 min-w-[300px]">
             <Search :size="16" class="opacity-30" />
             <input v-model="searchQuery" type="text" placeholder="检索 ID/行程号..." class="bg-transparent border-none text-xs font-black w-full focus:ring-0 outline-none" />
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
                <option value="low">低风险</option>
                <option value="medium">中风险</option>
                <option value="high">高风险</option>
             </select>
          </div>

          <!-- Clear Filters Button -->
          <button @click="resetFilters" 
             class="p-4 bg-slate-100 text-slate-400 rounded-full hover:bg-rose-50 hover:text-rose-600 transition-all flex items-center justify-center">
             <FilterX :size="18" />
          </button>
       </div>

       <div class="space-y-4">
          <div v-for="evt in paginatedViolations" :key="evt.id" 
             class="group p-6 rounded-[2.5rem] border hover:border-indigo-200 hover:shadow-xl hover:shadow-indigo-500/5 transition-all flex items-center gap-6 relative overflow-hidden text-left"
             :class="[themeClasses.surface, themeClasses.border]">
             
             <div class="shrink-0 relative">
                <img :src="evt.thumbnail" class="w-36 h-20 rounded-2xl object-cover shadow-lg group-hover:scale-105 transition-transform duration-500" />
                <div :class="['absolute top-2 left-2 px-2 py-0.5 rounded text-[8px] font-black uppercase tracking-tighter border', getLevelColor(evt.severity)]">
                   {{ evt.severity === 'high' ? '严重危机' : evt.severity === 'medium' ? '中度预警' : '轻度注意' }}
                </div>
             </div>
             
             <div class="flex-1 min-w-[200px] max-w-[300px] pr-8 border-r" :class="themeClasses.border">
                <h5 class="text-sm font-black tracking-tight mb-2 uppercase">{{ evt.type }}</h5>
                <div class="flex items-center gap-3 text-[10px] font-bold opacity-40">
                   <Navigation :size="12" /> {{ evt.plate }}
                </div>
             </div>

             <div class="flex-1 pr-8 flex items-center justify-between gap-8 text-[11px] font-bold opacity-50">
                <div class="flex items-center gap-8 min-w-0">
                   <div class="flex items-center gap-2 shrink-0">
                      <ShieldAlert :size="14" class="opacity-40" /> 编号: {{ evt.id }}
                   </div>
                   <div class="flex items-center gap-2 shrink-0">
                      <Clock :size="14" class="opacity-40" /> {{ evt.time }}
                   </div>
                   <div class="flex items-center gap-2 shrink-0">
                      <Activity :size="14" class="opacity-40" /> 行程: {{ evt.tripId.split('-')[1] }}
                   </div>
                </div>
                <div class="w-[92px] shrink-0 flex justify-end">
                  <div v-if="evt.status === '待审核'" class="px-4 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest border bg-amber-500/10 text-amber-600 border-amber-500/20 whitespace-nowrap">
                     待审核
                  </div>
                </div>
             </div>
             
             <div class="flex items-center gap-3 shrink-0">
                <button @click="openViolationDetail(evt)" class="p-3.5 rounded-2xl hover:text-indigo-600 border transition-all" :class="[themeClasses.surface, themeClasses.border, 'text-slate-400']">
                   <Eye :size="18" />
                </button>
             </div>
          </div>

          <!-- Empty State -->
          <div v-if="filteredViolations.length === 0" class="py-20 flex flex-col items-center justify-center opacity-20">
             <Search :size="64" class="mb-4" />
             <p class="font-black uppercase tracking-[0.3em]">未找到相关违规记录</p>
          </div>
       </div>
    </div>

    <!-- Detail Modal -->
    <div v-if="showViolationDetail && selectedViolation" class="fixed inset-0 z-50 flex items-center justify-center p-6 bg-black/40 backdrop-blur-md">
      <div class="w-full max-w-3xl rounded-[3rem] border shadow-2xl p-10 space-y-8 relative overflow-hidden" :class="[themeClasses.surface, themeClasses.border]">
        <button @click="showViolationDetail = false" class="absolute top-8 right-8 p-3 rounded-full hover:bg-black/5 transition-all text-slate-400"><X :size="20" /></button>

        <div class="flex items-center gap-6 border-b pb-8" :class="[themeClasses.border]">
          <div class="w-16 h-16 rounded-2xl bg-indigo-600 flex items-center justify-center text-white shadow-xl shadow-indigo-600/20">
            <FileSearch :size="28" />
          </div>
          <div>
            <h3 class="text-2xl font-black italic tracking-tighter">违规记录详情查阅</h3>
            <p class="text-[10px] font-black uppercase tracking-[0.2em] opacity-30 mt-1">Incident Evidence & Telemetry</p>
          </div>
          <div v-if="selectedViolation.status === '待审核'" class="ml-auto flex items-center gap-2 px-4 py-2 bg-amber-50 text-amber-600 rounded-xl border border-amber-100">
            <Timer :size="14" class="animate-pulse" />
            <span class="text-[10px] font-black uppercase tracking-widest">待审核</span>
          </div>
        </div>

        <div class="grid grid-cols-2 gap-10">
          <div class="space-y-4">
            <div v-for="(val, label) in {
                '违规编号': selectedViolation.id,
                '行程号': selectedViolation.tripId,
                '违规类型': selectedViolation.type,
                '发生时间': selectedViolation.time,
                '风险等级': selectedViolation.severity === 'high' ? '高风险' : (selectedViolation.severity === 'medium' ? '中风险' : '低风险')
              }" :key="label" class="flex justify-between items-center py-2 border-b border-dashed" :class="[themeClasses.border]">
                <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">{{ label }}</span>
                <span class="text-xs font-black">{{ val }}</span>
              </div>
          </div>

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

    <!-- 3. APPEAL TAB (Audit Channel) -->
    <div v-if="activeSubTab === 'appeal'" class="max-w-3xl mx-auto w-full animate-fade-in pb-12">
      <div :class="['p-12 rounded-[3.5rem] border shadow-2xl flex flex-col gap-10', themeClasses.surface, themeClasses.border]">
        <div class="space-y-4 text-center md:text-left">
          <h3 class="text-3xl font-black italic tracking-tighter uppercase whitespace-nowrap">异议申诉审核通道</h3>
          <p class="text-sm opacity-40 font-medium tracking-wide">如果您对AI判定结果或人工核验判罚有异议，请提交详细佐证材料</p>
        </div>

        <div class="space-y-8">
          <div class="space-y-3 text-left">
            <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">违规记录编号关联</label>
            <div :class="['relative flex items-center rounded-2xl border transition-all focus-within:ring-2 focus-within:ring-indigo-500/20', currentTheme === 'snow' ? 'bg-slate-50 border-slate-200' : 'bg-white/5 border-white/10']">
               <div class="pl-4 opacity-30">
                  <ShieldAlert :size="16" />
               </div>
               <select v-model="appealForm.violationId" class="w-full bg-transparent p-5 pr-12 text-sm font-black outline-none appearance-none cursor-pointer">
                 <option value="" class="text-slate-900 bg-white">-- 点击选择违规记录 --</option>
                 <option v-for="v in violations" :key="v.id" :value="v.id" class="text-slate-900 bg-white">{{ v.id }} - {{ v.type }} ({{ v.time }})</option>
               </select>
               <div class="absolute right-5 pointer-events-none opacity-30">
                  <ChevronDown :size="16" />
               </div>
            </div>
          </div>

          <div class="space-y-3 text-left">
            <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">申诉陈述理由</label>
            <textarea 
              v-model="appealForm.reason"
              placeholder="请详细描述实际驾驶过程中的客观环境或操作动机，以便我们进行高维度数据复核..."
              rows="6"
              :class="['w-full bg-white border px-8 py-6 rounded-[2rem] text-sm font-bold focus:outline-none focus:border-indigo-500 transition-all resize-none shadow-sm', themeClasses.border]"
            ></textarea>
          </div>

          <div class="space-y-3 text-left">
            <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">车载影像佐证</label>
            <div :class="['w-full border-2 border-dashed rounded-[3rem] p-12 flex flex-col items-center justify-center gap-6 transition-all hover:bg-black/5', themeClasses.border, 'hover:border-indigo-500/40 cursor-pointer']">
              <div class="w-20 h-20 rounded-3xl bg-indigo-500 shadow-xl shadow-indigo-500/20 text-white flex items-center justify-center">
                <MessageSquare :size="28" />
              </div>
              <div class="text-center">
                <p class="text-sm font-black uppercase tracking-widest mb-1">批量上传关联媒体文件</p>
                <p class="text-[10px] opacity-30 font-medium tracking-tight">DRIVE_RECORDER_FOOTAGE_V12.MP4 / RAW_IMAGE_BUFFER</p>
              </div>
            </div>
          </div>

          <button 
            @click="submitAppeal"
            class="w-full py-6 bg-indigo-600 hover:bg-indigo-500 text-white rounded-full font-black tracking-widest uppercase flex items-center justify-center gap-3 transition-all hover:scale-[1.02] active:scale-95 shadow-xl shadow-indigo-600/20"
          >
            提交至人工复核中心 <Send :size="18" />
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
