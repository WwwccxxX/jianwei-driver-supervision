<script setup lang="ts">
import { onMounted, ref, watch, nextTick } from 'vue';
import { 
  Users, AlertCircle, 
  ShieldAlert, ChevronRight, Monitor, History,
  PieChart as PieIcon, LineChart as LineIcon, BarChart3 as BarIcon,
  Clock, AlertTriangle, Megaphone, ArrowUpRight, Pin, MapPin, Activity, TrendingUp
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';
import IndividualMonitor from './IndividualMonitor.vue';
import FleetMonitor from './FleetMonitor.vue';

const props = defineProps<{
  activeSubTab: string;
}>();

const emit = defineEmits(['update:activeSubTab', 'open-announcements']);

const { themeClasses, currentTheme } = useTheme();

const monitorMetrics = [
  { label: '今日违规', value: '142', unit: '次', trend: '+12%', color: 'text-red-500', icon: AlertCircle },
  { label: '安全评分', value: '88.5', unit: '分', trend: '稳定', color: 'text-emerald-500', icon: Activity },
  { label: '今日行程', value: '328', unit: '趟', trend: '+15', color: 'text-slate-900', icon: MapPin },
];

const latestAnnouncements = [
  { id: 1, title: '车辆例检流程更新，轮胎与制动系统拍照需补充留档', type: 'internal', date: '05-29', isPinned: true },
  { id: 2, title: '夜间班次疲劳驾驶复核任务已下发至责任管理员', type: 'alert', date: '05-29', isPinned: true },
  { id: 3, title: '演示账号 负责车辆台账与例检进度，请于今日 18:00 前完成核查', type: 'notice', date: '05-29', isPinned: false },
];

const highRiskDriver = {
  name: '演示驾驶员',
  id: 'demo_driver',
  reason: '严重疲劳',
  value: '98%',
  image: 'https://picsum.photos/seed/risk/100/100'
};

const violationEvents = [
  { id: 1, driver: '示例驾驶员1', behavior: '超速行驶 (85km/h)', level: '严重', time: '10:32:15', levelColor: 'bg-red-500' },
  { id: 2, driver: '示例驾驶员2', behavior: '频繁变道', level: '中度', time: '10:30:10', levelColor: 'bg-orange-500' },
  { id: 3, driver: '示例驾驶员3', behavior: '疑似疲劳自我接管', level: '严重', time: '10:28:45', levelColor: 'bg-red-500' },
  { id: 4, driver: '示例驾驶员4', behavior: '接打电话', level: '轻度', time: '10:25:20', levelColor: 'bg-amber-500' },
  { id: 5, driver: '示例驾驶员5', behavior: '未系安全带', level: '轻度', time: '10:22:12', levelColor: 'bg-amber-500' },
  { id: 6, driver: '示例驾驶员6', behavior: '急转弯', level: '中度', time: '10:15:30', levelColor: 'bg-orange-500' },
];

const driverStatusLevels = [
  { label: '正常行驶', count: 72, color: '#10b981' },
  { label: '轻度提醒', count: 8, color: '#f59e0b' },
  { label: '中度警告', count: 3, color: '#f97316' },
  { label: '严重告警', count: 1, color: '#ef4444' },
  { label: '离线/休息', count: 12, color: '#64748b' },
];

const onlineOnlyLevels = driverStatusLevels.filter(l => l.label !== '离线/休息');
const totalOnlineCount = onlineOnlyLevels.reduce((acc, curr) => acc + curr.count, 0);

// Charts Logic
const chartRef = ref<HTMLElement | null>(null);
let myChart: echarts.ECharts | null = null;
const currentChartMode = ref<'pie' | 'line' | 'bar'>('line');

const initChart = async () => {
  await nextTick();
  if (!chartRef.value) return;
  
  if (myChart) myChart.dispose();
  myChart = echarts.init(chartRef.value);
  
  const isDark = currentTheme.value !== 'snow';
  const gridColor = isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)';
  const textColor = isDark ? 'rgba(255,255,255,0.3)' : 'rgba(0,0,0,0.4)';
  const accentColor = isDark ? '#fff' : '#6366f1'; // Indigo-500 for light theme visibility

  if (currentChartMode.value === 'pie') {
    myChart.setOption({
      tooltip: { trigger: 'item' },
      legend: { bottom: '0', icon: 'circle', textStyle: { color: textColor, fontSize: 10 } },
      series: [{
        name: '在线状态',
        type: 'pie',
        radius: ['45%', '70%'],
        center: ['50%', '45%'],
        avoidLabelOverlap: false,
        itemStyle: { borderRadius: 10, borderColor: isDark ? '#050505' : '#fff', borderWidth: 2 },
        label: { show: false },
        emphasis: { label: { show: true, fontSize: '16', fontWeight: 'bold', color: isDark ? '#fff' : '#000' } },
        data: onlineOnlyLevels.map(l => ({ value: l.count, name: l.label, itemStyle: { color: l.color } }))
      }]
    });
  } else if (currentChartMode.value === 'bar') {
    myChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: '3%', right: '4%', bottom: '5%', top: '5%', containLabel: true },
      xAxis: {
        type: 'category',
        data: ['总计', ...onlineOnlyLevels.map(l => l.label)],
        axisLine: { show: false },
        axisTick: { show: false },
        axisLabel: { color: textColor, fontSize: 10 }
      },
      yAxis: { type: 'value', splitLine: { lineStyle: { color: gridColor } }, axisLabel: { color: textColor } },
      series: [{
        data: [
          { value: totalOnlineCount, itemStyle: { color: accentColor, opacity: 0.8 } },
          ...onlineOnlyLevels.map(l => ({ value: l.count, itemStyle: { color: l.color } }))
        ],
        type: 'bar',
        barWidth: '35%',
        itemStyle: { borderRadius: [8, 8, 0, 0] }
      }]
    });
  } else {
    // Multi-Series Line Chart
    myChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'cross' } },
      legend: { top: '0', right: '0', icon: 'circle', textStyle: { color: textColor, fontSize: 10 } },
      grid: { left: '3%', right: '4%', bottom: '5%', top: '15%', containLabel: true },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: ['00:00', '04:00', '08:00', '12:00', '16:00', '20:00', '23:59'],
        axisLine: { show: false }, axisTick: { show: false },
        axisLabel: { color: textColor, fontSize: 10 }
      },
      yAxis: { type: 'value', splitLine: { lineStyle: { color: gridColor } }, axisLabel: { color: textColor } },
      series: [
        { name: '全部在线', type: 'line', smooth: true, showSymbol: false, lineStyle: { width: 4 }, itemStyle: { color: accentColor }, data: [75, 65, 110, 95, 115, 100, 85] },
        { name: '正常行驶', type: 'line', smooth: true, showSymbol: false, lineStyle: { width: 2 }, itemStyle: { color: '#10b981' }, data: [65, 58, 85, 75, 92, 80, 70] },
        { name: '轻度提醒', type: 'line', smooth: true, showSymbol: false, lineStyle: { width: 2, type: 'dotted' }, itemStyle: { color: '#f59e0b' }, data: [5, 3, 15, 10, 15, 12, 10] },
        { name: '中/重警告', type: 'line', smooth: true, showSymbol: false, lineStyle: { width: 2 }, itemStyle: { color: '#ef4444' }, data: [5, 4, 10, 10, 8, 8, 5] }
      ]
    });
  }
};

onMounted(() => {
  if (props.activeSubTab === 'overview') initChart();
});

watch([() => props.activeSubTab, currentChartMode, currentTheme], () => {
    if (props.activeSubTab === 'overview') initChart();
});

const setChartMode = (mode: 'pie' | 'line' | 'bar') => {
  currentChartMode.value = mode;
};

const locateDriver = (driver: string) => {
  console.log(`快速锁定驾驶员: ${driver}`);
};
</script>

<template>
  <div class="space-y-10 pb-8">
    <!-- 视图: 实时看板 + 概览 -->
    <div v-if="activeSubTab === 'overview'" class="animate-fade-rise space-y-8">
      
      <!-- Integrated System Bulletin Ticker -->
      <div @click="emit('open-announcements')" :class="['p-1 rounded-full border flex items-center gap-4 group cursor-pointer transition-all hover:bg-blue-500/5 relative overflow-hidden', themeClasses.surface, themeClasses.border]">
         <!-- Decorative Pattern on the left -->
         <div class="absolute left-0 top-0 bottom-0 w-32 opacity-[0.03] pointer-events-none overflow-hidden">
            <div class="absolute inset-0" style="background-image: radial-gradient(circle at 2px 2px, currentColor 1px, transparent 0); background-size: 8px 8px;"></div>
            <div class="absolute -left-4 top-1/2 -translate-y-1/2 w-16 h-16 border-2 rounded-full border-current opacity-20"></div>
         </div>

         <div class="flex items-center gap-3 bg-blue-600 text-white px-6 py-2.5 rounded-full shadow-lg shadow-blue-500/20 shrink-0 relative z-10">
            <Megaphone :size="16" class="animate-bounce" />
            <span class="text-[11px] font-black uppercase tracking-widest whitespace-nowrap">系统实时快讯</span>
         </div>
         <div class="flex-1 overflow-hidden relative">
            <div class="flex items-center gap-12 whitespace-nowrap animate-ticker">
               <div v-for="a in [...latestAnnouncements, ...latestAnnouncements]" :key="a.id" class="flex items-center gap-3">
                  <span :class="['text-[9px] font-black px-2 py-0.5 rounded uppercase tracking-tighter', 
                     a.type === 'update' ? 'bg-blue-500/20 text-blue-400' : 'bg-red-500/20 text-red-500'
                  ]">{{ a.type }}</span>
                  <span class="text-[13px] font-bold opacity-60">{{ a.title }}</span>
                  <span class="text-[11px] font-mono opacity-20 tracking-tighter">{{ a.date }}</span>
               </div>
            </div>
         </div>
         <div class="flex items-center gap-2 pr-6 opacity-0 group-hover:opacity-100 transition-opacity">
            <span class="text-[11px] font-black text-blue-500 uppercase tracking-widest">点击查看详情</span>
            <ArrowUpRight :size="14" class="text-blue-500" />
         </div>
      </div>

      <!-- 核心指标块 (4个框框) -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div 
          v-for="m in monitorMetrics" 
          :key="m.label" 
          :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]"
        >
          <div class="flex items-center justify-between relative z-10">
             <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ m.label }}</span>
             <div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border', themeClasses.item, themeClasses.border]">
                {{ m.trend }}
             </div>
          </div>
          <div class="flex items-baseline gap-6 mt-4 relative z-10">
            <span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', m.color || themeClasses.text]">{{ m.value }}</span>
            <span class="text-base font-black opacity-30">{{ m.unit }}</span>
          </div>
          <!-- Decorative Background Icon -->
          <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="m.color">
             <component :is="m.icon" :size="100" />
          </div>
        </div>

        <!-- 最高危驾驶员 card -->
        <div :class="['pt-6 px-8 pb-8 border relative overflow-hidden group rounded-3xl flex flex-col justify-between h-36 border-red-500/30 bg-red-500/5', themeClasses.surface]">
          <div class="flex items-center justify-between relative z-10">
             <span class="text-[13px] font-black uppercase tracking-[0.1em] text-red-500/60 flex items-center gap-2">
                <AlertTriangle :size="14" /> 最高危预警
             </span>
             <div class="w-8 h-8 rounded-full overflow-hidden border border-red-500/20">
                <img :src="highRiskDriver.image" alt="Risk" class="w-full h-full object-cover grayscale opacity-80" />
             </div>
          </div>
          <div class="flex items-end justify-between relative z-10 mt-3">
            <div class="flex flex-col">
               <span :class="['text-4xl font-black italic tracking-tighter leading-none text-red-500 transition-transform group-hover:scale-105 duration-500']">{{ highRiskDriver.name }}</span>
               <span class="text-[10px] font-mono opacity-40 mt-1 uppercase tracking-widest">{{ highRiskDriver.reason }}</span>
            </div>
            <div class="text-right">
               <span class="text-xl font-mono text-red-500 font-bold italic">{{ highRiskDriver.value }}</span>
               <p class="text-[9px] font-mono opacity-30 uppercase">疲劳度</p>
            </div>
          </div>
          <!-- Decorative Background Icon -->
          <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700 text-red-500">
             <ShieldAlert :size="100" />
          </div>
        </div>
      </div>

      <!-- 分析矩阵与实时流 -->
      <div class="grid grid-cols-1 xl:grid-cols-12 gap-6 items-stretch">
         <!-- 左侧图表 -->
         <div :class="['xl:col-span-8 border p-12 flex flex-col relative rounded-[2.5rem]', themeClasses.surface, themeClasses.border]">
            <div class="flex justify-between items-start mb-12">
               <div>
                 <h3 class="text-2xl font-bold tracking-[0.3em] uppercase mb-1">安全预警分析矩阵</h3>
                 <p :class="['text-[10px] font-display italic opacity-20 tracking-widest', themeClasses.text]">多维行为智能观测系统</p>
               </div>
               <!-- 图表切换器 -->
               <div :class="['flex p-1 rounded-xl border', themeClasses.border, themeClasses.item]">
                 <button 
                    @click="setChartMode('line')"
                    :class="['p-2.5 rounded-lg transition-all', currentChartMode === 'line' ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
                 >
                    <LineIcon :size="16" />
                 </button>
                 <button 
                    @click="setChartMode('bar')"
                    :class="['p-2.5 rounded-lg transition-all', currentChartMode === 'bar' ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
                 >
                    <BarIcon :size="16" />
                 </button>
                 <button 
                    @click="setChartMode('pie')"
                    :class="['p-2.5 rounded-lg transition-all', currentChartMode === 'pie' ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
                 >
                    <PieIcon :size="16" />
                 </button>
               </div>
            </div>
            
            <div ref="chartRef" class="flex-1 w-full min-h-[460px]"></div>

            <div class="mt-8 flex flex-wrap items-center gap-8 pt-8 border-t" :class="themeClasses.border">
               <div class="flex items-center gap-3">
                  <div class="w-2.5 h-2.5 rounded-full bg-blue-500 shadow-[0_0_8px_rgba(59,130,246,0.3)]"></div>
                  <span class="text-[10px] font-bold opacity-80 uppercase tracking-widest">全部在线 ({{ totalOnlineCount }})</span>
               </div>
               <div v-for="level in onlineOnlyLevels" :key="level.label" class="flex items-center gap-3">
                  <div class="w-2.5 h-2.5 rounded-full" :style="{ backgroundColor: level.color }"></div>
                  <span class="text-[10px] font-bold opacity-30 uppercase tracking-widest">{{ level.label }} ({{ level.count }})</span>
               </div>
            </div>
         </div>

         <!-- 右侧：实时违规事件流 -->
         <div :class="['xl:col-span-4 border flex flex-col relative rounded-[2.5rem] overflow-hidden min-h-[750px] max-h-[750px]', themeClasses.surface, themeClasses.border]">
            <div class="p-8 border-b flex items-center justify-between" :class="themeClasses.border">
               <div class="flex items-center gap-3">
                  <div class="p-2 bg-red-500 rounded-lg">
                    <ShieldAlert :size="18" class="text-white animate-pulse" />
                  </div>
                  <div>
                    <h4 class="text-lg font-bold tracking-widest uppercase">实时违规事件流</h4>
                    <p class="text-[9px] opacity-30 font-mono tracking-tighter uppercase italic">推送中...</p>
                  </div>
               </div>
               <span class="text-[10px] font-mono opacity-30">更新于 2s 前</span>
            </div>

            <div class="flex-1 overflow-y-auto custom-scrollbar no-scrollbar p-6 space-y-4 max-h-[600px]">
               <div 
                  v-for="event in violationEvents" 
                  :key="event.id"
                  @click="locateDriver(event.driver)"
                  :class="['p-5 border rounded-2xl group cursor-pointer transition-all hover:translate-x-1', themeClasses.border, 'hover:' + themeClasses.item]"
               >
                  <div class="flex items-center justify-between mb-3">
                     <div class="flex items-center gap-3">
                        <div :class="['w-1.5 h-6 rounded-full', event.levelColor]"></div>
                        <span class="text-sm font-bold tracking-tight">{{ event.driver }}</span>
                     </div>
                     <div class="flex items-center gap-2 opacity-30">
                        <Clock :size="12" />
                        <span class="text-[10px] font-mono">{{ event.time }}</span>
                     </div>
                  </div>
                  <div class="flex items-center justify-between">
                     <span class="text-[11px] opacity-40 flex items-center gap-2">
                        <AlertTriangle :size="12" /> {{ event.behavior }}
                     </span>
                     <ChevronRight :size="16" class="opacity-0 group-hover:opacity-40 transition-opacity" />
                  </div>
               </div>
            </div>

            <!-- 数据源标记 -->
            <div class="p-6 pt-0">
               <div :class="['p-4 rounded-xl border flex items-center justify-between opacity-30', themeClasses.border]">
                  <div class="flex items-center gap-3 text-[10px] font-mono">
                     <div class="w-1.5 h-1.5 bg-emerald-500 rounded-full"></div>
                     后端流已连接
                  </div>
                  <span class="text-[10px] font-mono tracking-tighter">接入端: JW-GATE-01</span>
               </div>
            </div>
         </div>
      </div>
    </div>

    <!-- 驾驶员明细 (个体监控) -->
    <div v-else-if="activeSubTab === 'driver-detail'" class="h-full">
      <IndividualMonitor :activeSubTab="activeSubTab" />
    </div>

    <!-- 全局视野 (多路视频墙) -->
    <div v-else-if="activeSubTab === 'fleet-view'" class="h-full">
      <FleetMonitor />
    </div>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.animate-fade-rise { animation: fade-rise 1s cubic-bezier(0.23, 1, 0.32, 1) both; }

@keyframes ticker {
  0% { transform: translateX(0); }
  100% { transform: translateX(-50%); }
}
.animate-ticker { animation: ticker 40s linear infinite; }
.animate-ticker:hover { animation-play-state: paused; }

@keyframes fade-rise { from { opacity: 0; transform: translateY(20px); } to { opacity: 1; transform: translateY(0); } }
.custom-scrollbar::-webkit-scrollbar { width: 4px; }
.custom-scrollbar::-webkit-scrollbar-thumb { background: currentColor; opacity: 0.1; border-radius: 10px; }
</style>
