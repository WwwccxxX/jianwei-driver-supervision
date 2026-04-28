<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick, computed, watch, inject } from 'vue';
import { useRoute } from 'vue-router';
import { 
  FileBarChart, FileText, Bell, TrendingUp, Users, 
  ChevronRight, ArrowLeft, Download, Printer, Share2, 
  Search, CheckCircle2, LayoutDashboard, Clock, ShieldCheck,
  Calendar, Info, AlertCircle, AlertTriangle, Sparkles, FileSearch,
  Filter, Eye, FilterX, SkipBack, SkipForward
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';

const { themeClasses, currentTheme } = useTheme();

// --- 接收来自父级 Layout 的状态控制 ---
const props = defineProps<{
  activeSubTab?: 'hub' | 'archives' | 'fleet' | 'monthly';
}>();

const route = useRoute();
const isDriver = computed(() => route.path.startsWith('/driver'));
const currentDriverName = '王建国';

const emit = defineEmits(['update:activeSubTab', 'open-announcements']);

const globalSelectedDriver = inject<any>('globalSelectedDriver');

// --- 核心导航状态 ---
const internalActiveSubTab = ref<'hub' | 'archives' | 'fleet' | 'monthly'>('hub');
const selectedArchives = ref<string[]>([]);
const isAllSelected = computed(() => {
  return selectedArchives.value.length > 0 && selectedArchives.value.length === driverArchives.length;
});
const toggleSelectAll = () => {
  if (isAllSelected.value) {
    selectedArchives.value = [];
  } else {
    selectedArchives.value = driverArchives.map(a => a.id);
  }
};
const toggleSelect = (id: string) => {
  const index = selectedArchives.value.indexOf(id);
  if (index > -1) {
    selectedArchives.value.splice(index, 1);
  } else {
    selectedArchives.value.push(id);
  }
};

const selectedDriverInArchive = ref<any>(null);

// Force specific driver for drivers
const currentDriverArchive = computed(() => {
  const target = driverArchives.find(a => a.name === currentDriverName);
  if (target) return target;
  // Fallback with mock data
  return {
    id: 'REP-001',
    name: currentDriverName,
    score: 95,
    level: '安全',
    risk: '低风险',
    date: '2026-04-28 10:00',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Felix',
    summary: '驾驶习惯优秀，本月各项指标表现优越。建议继续保持。'
  };
});

// --- 局部控制状态 ---
const hubTrendRange = ref<'week' | 'month' | 'year'>('week'); // 报告中枢的镜像图表切换
const fleetReportType = ref<'day' | 'week' | 'month' | 'year'>('month'); // 车队详细报告的时间类型
const isGeneratingReport = ref(false);
const isSharing = ref(false);

// --- 模拟统计数据 ---
const hubStats = {
  published: 1428,
  unread: 12
};

const unreadDrivers = [
  { id: 'DC-8201', name: '李明', time: '10:45', risk: '波动性疲劳', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=1' },
  { id: 'DC-8204', name: '张强', time: '11:20', risk: '高频闭眼', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=2' },
  { id: 'DC-8207', name: '赵五', time: '13:15', risk: '分心状态', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=3' },
  { id: 'DC-8210', name: '王伟', time: '14:20', risk: '视线偏移', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=4' },
  { id: 'DC-8212', name: '孙琪', time: '15:10', risk: '接打电话', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=5' },
  { id: 'DC-8215', name: '周杰', time: '15:45', risk: '抽烟行为', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=6' },
  { id: 'DC-8218', name: '吴凡', time: '16:20', risk: '疲劳驾驶', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=7' },
  { id: 'DC-8221', name: '郑义', time: '16:50', risk: '未系安全带', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=8' },
  { id: 'DC-8224', name: '陈诚', time: '17:15', risk: '双手脱靶', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=9' },
  { id: 'DC-8227', name: '林静', time: '17:40', risk: '异常视线', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=10' },
];

// --- 档案库数据与过滤逻辑 ---
const archiveSearchQuery = ref('');
const archiveMonth = ref('2026-04');
const archiveLevel = ref('all');
const archiveCurrentPage = ref(1);
const archivePageSize = ref(10);

const driverArchivesBase = [
  { id: 'REP-001', name: '王建国', score: 94, level: '安全', risk: '无显著风险', date: '2026-04-23 09:12', avatar: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=100' },
  { id: 'REP-002', name: '李明', score: 72, level: '中风险', risk: '波动性疲劳', date: '2026-04-23 10:45', avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=100' },
  { id: 'REP-003', name: '王志伟', score: 88, level: '安全', risk: '环境干扰分心', date: '2026-04-22 16:30', avatar: 'https://images.unsplash.com/photo-1599566150163-29194dcaad36?w=100' },
  { id: 'REP-004', name: '张强', score: 56, level: '高风险', risk: '高频异常闭眼', date: '2026-04-23 11:20', avatar: 'https://images.unsplash.com/photo-1560250097-0b93528c311a?w=100' },
  { id: 'REP-005', name: '赵敏', score: 91, level: '安全', risk: '无显著风险', date: '2026-04-21 08:30', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Min' },
  { id: 'REP-006', name: '孙华', score: 84, level: '安全', risk: '轻微视线飘移', date: '2026-04-21 14:15', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Sun' },
  { id: 'REP-007', name: '周琴', score: 68, level: '中风险', risk: '深夜疲劳驾驶', date: '2026-04-20 02:40', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Zhou' },
  { id: 'REP-008', name: '李磊', score: 75, level: '中风险', risk: '分心接打电话', date: '2026-04-20 11:55', avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Lei' },
];

const driverArchives = Array.from({ length: 42 }).map((_, i) => {
  const base = driverArchivesBase[i % driverArchivesBase.length];
  const name = i < driverArchivesBase.length ? base.name : ['郑义', '刘伟', '刘芳', '陈志远', '郭嘉', '荀彧', '黄月英', '马超'][i % 8] + (Math.floor(i/8));
  
  // Custom mock data for current driver to show monthly history
  const isTargetDriver = name === currentDriverName;
  const score = isTargetDriver ? (92 + Math.floor(Math.random() * 6)) : Math.floor(40 + Math.random() * 59);
  
  return {
    ...base,
    id: `REP-${(i + 1).toString().padStart(3, '0')}`,
    name,
    date: `2026-0${4 - Math.floor(i/20)}-${(23 - Math.floor(i/4) % 20).toString().padStart(2, '0')} 1${i%8}:00`,
    score,
    summary: isTargetDriver ? "驾驶行为高度规范。本月在复杂交通环境下保持了极高的注意力，PERCLOS 指标保持在 0.5% 以下。建议继续保持平稳的防御性驾驶习惯。" : undefined
  };
}).map(item => ({
  ...item,
  level: item.score >= 90 ? '安全' : (item.score >= 70 ? '中风险' : '高风险')
}));

// 同步父级状态
watch(() => props.activeSubTab, (newVal) => {
  if (newVal && newVal !== internalActiveSubTab.value) {
    internalActiveSubTab.value = newVal;
    if (newVal === 'hub') nextTick(() => initMirrorChart());
    
    if (newVal === 'archives') {
      selectedDriverInArchive.value = null;
      if (globalSelectedDriver?.value) {
        const driver = globalSelectedDriver.value;
        const existingArchive = driverArchives.find(a => a.name === driver.name);
        selectedDriverInArchive.value = existingArchive || {
          id: `REP-${driver.employeeId || 'NEW'}`,
          name: driver.name,
          score: driver.score || 95,
          level: (driver.score || 95) >= 90 ? '安全' : '中风险',
          date: new Date().toISOString().split('T')[0] + ' 10:00',
          avatar: driver.avatar
        };
      }
    }

    if (isDriver.value && newVal === 'monthly') {
      selectedDriverInArchive.value = currentDriverArchive.value;
    }
  }
}, { immediate: true });

watch(internalActiveSubTab, (newVal) => {
  if (isDriver.value && newVal === 'monthly') {
     selectedDriverInArchive.value = currentDriverArchive.value;
  }
});

const filteredArchives = computed(() => {
  return driverArchives.filter(a => {
    // If driver role, strictly filter by their name first
    if (isDriver.value && a.name !== currentDriverName) return false;

    const matchesSearch = !archiveSearchQuery.value || a.name.includes(archiveSearchQuery.value) || a.id.includes(archiveSearchQuery.value);
    const matchesMonth = !archiveMonth.value || a.date.startsWith(archiveMonth.value);
    const matchesLevel = archiveLevel.value === 'all' || 
                        (archiveLevel.value === 'safe' && a.level === '安全') ||
                        (archiveLevel.value === 'medium' && a.level === '中风险') ||
                        (archiveLevel.value === 'high' && a.level === '高风险');
    return matchesSearch && matchesMonth && matchesLevel;
  });
});

const paginatedArchives = computed(() => {
  const start = (archiveCurrentPage.value - 1) * archivePageSize.value;
  return filteredArchives.value.slice(start, start + archivePageSize.value);
});

const totalArchivePages = computed(() => Math.ceil(filteredArchives.value.length / archivePageSize.value));

watch([archiveSearchQuery, archiveMonth, archiveLevel, archivePageSize], () => {
  archiveCurrentPage.value = 1;
});

const generatedFleetReport = computed(() => {
  const titles = { day: '今日车队安全运营审计', week: '本周车队安全趋势报告', month: '本月车队全域合规白皮书', year: '2026 年度车队安全治理总览' };
  return {
    title: titles[fleetReportType.value],
    date: new Date().toLocaleDateString(),
    complianceRate: '94.2%',
    riskCount: fleetReportType.value === 'day' ? '3' : fleetReportType.value === 'week' ? '24' : '112',
    executiveSummary: `基于 Vision Intelligence Core 在${fleetReportType.value === 'day' ? '过去 24 小时' : '本周期'}内对全域 ${fleetReportType.value === 'day' ? '450' : '48200'} 条视频行为特征卷积分析。车队整体合规性能保持在较高水平，但夜间时段的疲劳风险有所抬头。`,
    keyFindings: [
      { tag: '疲劳驾驶', content: '由于本周期作业强度增加， PERCLOS 闭眼占比指标在 02:00-05:00 时段出现显著波峰。' },
      { tag: '分心干扰', content: '部分驾驶员在长直公路行驶期间，视线偏移率增加了 8%，AI 已自动下发语音提醒。' },
      { tag: '姿态偏差', content: '新入职人员在座椅靠背角度调整上存在偏差，可能导致感知相机追踪精度下降。' }
    ],
    aiSuggestions: '系统建议调整下一周期的夜间值班排班表，并针对高风险人员强制下发“视线追踪矫正”增强包。'
  };
});

const mirrorChartRef = ref<HTMLElement | null>(null);
let mirrorChart: echarts.ECharts | null = null;

const initMirrorChart = () => {
  if (!mirrorChartRef.value) return;
  mirrorChart?.dispose();
  mirrorChart = echarts.init(mirrorChartRef.value);
  
  const labels = hubTrendRange.value === 'week' ? ['周一', '周二', '周三', '周四', '周五', '周六', '周日'] :
                 hubTrendRange.value === 'month' ? ['W1', 'W2', 'W3', 'W4'] : ['Q1', 'Q2', 'Q3', 'Q4'];
  
  const data = hubTrendRange.value === 'week' ? [82, 85, 84, 88, 86, 89, 87] :
               hubTrendRange.value === 'month' ? [83, 87, 85, 88] : [81, 84, 88, 89];

  mirrorChart.setOption({
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    tooltip: { trigger: 'axis', backgroundColor: 'rgba(255,255,255,0.9)', borderRadius: 12 },
    xAxis: { type: 'category', data: labels, axisLine: { show: false }, axisTick: { show: false } },
    yAxis: { type: 'value', min: 70, max: 100, splitLine: { lineStyle: { type: 'dashed', opacity: 0.1 } } },
    series: [{
      name: '车队合规率',
      type: 'line',
      smooth: true,
      data: data,
      color: '#3b82f6',
      symbolSize: 8,
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(59, 130, 246, 0.2)' },
          { offset: 1, color: 'rgba(59, 130, 246, 0)' }
        ])
      },
      lineStyle: { width: 4 }
    }]
  });
};

const switchTab = (tab: 'hub' | 'archives' | 'fleet') => {
  internalActiveSubTab.value = tab;
  emit('update:activeSubTab', tab);
  selectedDriverInArchive.value = null;
  if (tab === 'hub') nextTick(() => initMirrorChart());
};

const handleFleetTypeChange = (type: any) => {
  fleetReportType.value = type;
  generateReport();
};

const generateReport = () => {
  isGeneratingReport.value = true;
  setTimeout(() => isGeneratingReport.value = false, 1200);
};

const exportReport = (title: string) => {
  const fileName = `${title}_${new Date().toISOString().split('T')[0]}.md`;
  
  const dummyContent = `
# VISION INTELLIGENCE | 安全审计报告
> **生成时间**: ${new Date().toLocaleString()}
> **审计对象**: ${title}
> **安全等级**: TOP SECRET (机密)

---

## 1. 执行摘要 (Executive Summary)
本报告由 **Vision Intelligence AI Auditor** 引擎自动生成。基于多维实时遥测数据与卷积神经网络分析，对目标对象进行了深度安全基准对标。

## 2. 核心数据发现
*   **综合合规率**: 稳定处于监控基准线以上。
*   **异常偏离度**: 极低，未检测到系统性风险。
*   **行为特征**: 驾驶专注度高，疲劳反馈阈值正常。

## 3. 审计结论
建议维持当前的监控频率，无需人工干预。

---
*© 2026 Vision Intelligence Safety Systems*
  `;
  const blob = new Blob([dummyContent], { type: 'text/markdown' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  a.click();
  URL.revokeObjectURL(url);
};

const printReport = () => {
  window.print();
};

const shareReport = async (title: string) => {
  if (isSharing.value) return;
  if (navigator.share) {
    try {
      isSharing.value = true;
      await navigator.share({
        title: title,
        text: `安全审计报告: ${title} - 由 Vision Intelligence AI 系统生成`,
        url: window.location.href
      });
    } catch (error: any) {
      if (error.name !== 'AbortError' && !error.message.includes('cancellation')) {
        console.error('Share failed:', error);
      }
    } finally {
      isSharing.value = false;
    }
  } else {
    try {
      await navigator.clipboard.writeText(window.location.href);
      alert('报告链接已复制到剪贴板，可进行分享。');
    } catch (err) {
      console.error('Clipboard failed:', err);
    }
  }
};

onMounted(() => {
  if (internalActiveSubTab.value === 'hub') initMirrorChart();
  window.addEventListener('resize', () => mirrorChart?.resize());
});

onUnmounted(() => mirrorChart?.dispose());
</script>

<template>
  <div class="h-full flex flex-col space-y-8 animate-fade-in">
    
    <!-- 1. 报告中枢主体 -->
    <div v-if="internalActiveSubTab === 'hub'" class="flex-1 space-y-8 animate-fade-in">
       <!-- 数据概览 -->
       <div class="grid grid-cols-1 md:grid-cols-4 gap-6">
          <div v-for="stat in [
            { label: '已发布智能报告总量', value: hubStats.published, unit: '份', icon: FileText, color: 'text-slate-900' },
            { label: '未处理人数', value: hubStats.unread, unit: '人', icon: Users, color: 'text-amber-500' },
            { label: '本月报告数', value: 328, unit: '份', icon: Calendar, color: 'text-blue-500' },
            { label: '本年报告数', value: '4,120', unit: '份', icon: TrendingUp, color: 'text-emerald-500' }
          ]" :key="stat.label" :class="['pt-6 px-8 pb-8 rounded-3xl border relative overflow-hidden shadow-sm flex flex-col justify-between h-36 transition-all duration-500 hover:border-current group', themeClasses.surface, themeClasses.border]">
             <div class="relative z-10" :class="stat.color">
                <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ stat.label }}</span>
                <div class="flex items-baseline gap-6 mt-4">
                   <div class="text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500">{{ stat.value }}</div>
                   <span class="text-base font-black opacity-30">{{ stat.unit }}</span>
                </div>
             </div>
             <!-- Decorative Background Icon -->
             <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="stat.color">
                <component :is="stat.icon" :size="100" />
             </div>
          </div>
       </div>

       <!-- 核心看板 -->
       <div class="grid grid-cols-12 gap-8">
          <div class="col-span-12 lg:col-span-9">
             <div :class="['p-10 rounded-[3rem] border shadow-sm relative h-[600px] flex flex-col', themeClasses.surface, themeClasses.border]">
                <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-6 mb-8 shrink-0">
                   <h3 class="text-xl font-black tracking-tight">车队合规性波动镜像</h3>
                   <div class="flex p-1 rounded-2xl bg-black/5" :class="themeClasses.border">
                      <button v-for="t in [
                        {id: 'week', label: 'WEEK'}, {id: 'month', label: 'MONTH'}, {id: 'year', label: 'YEAR'}
                      ]" :key="t.id"
                      @click="hubTrendRange = t.id as any; initMirrorChart()"
                      :class="['px-6 py-2 rounded-xl text-[9px] font-black transition-all', 
                        hubTrendRange === t.id ? 'bg-white shadow-lg text-blue-600' : 'opacity-40']">
                        {{ t.label }}
                      </button>
                   </div>
                </div>
                <div ref="mirrorChartRef" class="w-full flex-1 min-h-0"></div>
             </div>
          </div>
          <!-- 未查看人员名单 -->
          <div class="col-span-12 lg:col-span-3">
             <div :class="['p-10 rounded-[3rem] border border-blue-600/10 h-[600px] flex flex-col', themeClasses.surface, themeClasses.border]">
                <h3 class="text-xl font-black tracking-tight mb-8 shrink-0">未查看报告人员</h3>
                <div class="flex-1 space-y-3 overflow-y-auto no-scrollbar pr-1">
                   <div v-for="driver in unreadDrivers" :key="driver.id" 
                      class="p-4 rounded-2xl bg-black/[0.02] border border-transparent hover:border-blue-600/20 flex items-center gap-4 group transition-all cursor-pointer">
                      <div class="relative shrink-0">
                         <img :src="driver.avatar" class="w-11 h-11 rounded-xl object-cover shadow-lg grayscale group-hover:grayscale-0 transition-all duration-500 border border-black/5" />
                         <div class="absolute -top-1 -right-1 w-2.5 h-2.5 bg-rose-500 rounded-full border-2 border-white"></div>
                      </div>
                      <div class="overflow-hidden">
                         <div class="text-xs font-black truncate">{{ driver.name }}</div>
                         <div class="text-[9px] font-mono opacity-30 mt-0.5 tracking-tight">{{ driver.id }}</div>
                      </div>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- 2. 驾驶员安全档案库主体 -->
    <div v-else-if="internalActiveSubTab === 'archives' || internalActiveSubTab === 'monthly'" class="flex-1 space-y-8 animate-fade-in h-auto">
       <div v-if="!selectedDriverInArchive" class="space-y-8 h-auto">
          <!-- 档案搜索与高级过滤栏 -->
          <div :class="['p-1.5 rounded-[2.5rem] border shadow-2xl backdrop-blur-3xl transition-all', themeClasses.surface, themeClasses.border]">
             <div class="flex items-center gap-2">
                <div :class="['flex items-center gap-3 rounded-[2rem] px-5 py-3 border flex-1 group transition-all', 
                   currentTheme === 'snow' ? 'bg-white border-slate-200 focus-within:ring-4 focus-within:ring-emerald-500/10' : 'bg-black/10 border-white/5 focus-within:bg-emerald-500/5 focus-within:border-emerald-500/20']">
                   <div class="p-1 px-2 rounded-lg bg-emerald-500/10 text-emerald-500">
                      <Search :size="16" />
                   </div>
                   <input v-model="archiveSearchQuery" type="text" placeholder="搜索驾驶员姓名 / 工号" class="bg-transparent border-none text-[13px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-30" />
                </div>
                <div :class="['flex items-center gap-0.5 rounded-[2rem] p-1 border', 
                   currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                   <div class="relative group/date flex items-center gap-2 px-4 py-2 hover:bg-emerald-500/5 rounded-full transition-colors cursor-pointer">
                      <Calendar :size="14" class="opacity-30 group-hover/date:text-emerald-400" />
                      <span class="text-[12px] font-black min-w-[80px] text-center">{{ archiveMonth || '未选择' }}</span>
                      <input v-model="archiveMonth" type="month" class="absolute inset-0 opacity-0 cursor-pointer z-10 outline-none focus:ring-0" />
                   </div>
                   <div class="w-px h-4 bg-current opacity-5 mx-1"></div>
                   <div class="flex items-center gap-2 px-4 py-2 hover:bg-emerald-500/5 rounded-full transition-colors group">
                      <ShieldCheck :size="14" class="opacity-30 group-hover:text-emerald-400" />
                      <select v-model="archiveLevel" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[100px] appearance-none text-center">
                         <option value="all">安全等级 (全部)</option>
                         <option value="safe">安全 (绿)</option>
                         <option value="medium">中风险 (黄)</option>
                         <option value="high">严重风险 (红)</option>
                      </select>
                   </div>
                </div>
                <div class="flex items-center gap-1.5 ml-2 pr-1">
                   <button @click="archiveSearchQuery = ''; archiveMonth = '2026-04'; archiveLevel = 'all'" 
                      :class="['p-3.5 rounded-full border transition-all', 
                         currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 text-slate-400 hover:text-emerald-600 hover:bg-white hover:border-emerald-200' : 'bg-white/5 border border-white/5 text-white/20 hover:bg-white/10 hover:text-white']">
                      <FilterX :size="18" />
                   </button>
                   <button class="px-8 py-3.5 bg-emerald-600 text-white rounded-full font-black text-xs uppercase tracking-[0.2em] shadow-xl shadow-emerald-600/20 hover:bg-emerald-500 transition-all hover:scale-105 active:scale-95 outline-none">
                      批量导出
                   </button>
                </div>
             </div>
          </div>

          <!-- 档案矩阵列表 -->
          <div :class="['border rounded-[2.5rem] overflow-hidden backdrop-blur-sm', themeClasses.surface, themeClasses.border]">
             <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse">
                   <thead>
                      <tr class="bg-emerald-500/[0.03] text-[13px] font-black uppercase tracking-[0.2em] text-emerald-600/60">
                         <th class="px-8 py-7 border-b border-white/5">
                            <div @click="toggleSelectAll" class="w-5 h-5 rounded border-2 border-emerald-500/30 flex items-center justify-center cursor-pointer hover:border-emerald-500 transition-all">
                               <div v-if="isAllSelected" class="w-2.5 h-2.5 bg-emerald-500 rounded-sm"></div>
                            </div>
                         </th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">发布时间</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">驾驶员档案主体</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">综合安全得分</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">系统研判等级</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">查看时间</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">档案溯源</th>
                      </tr>
                   </thead>
                   <tbody class="divide-y border-white/5" :class="themeClasses.border">
                      <tr v-for="archive in paginatedArchives" :key="archive.id" 
                         class="group hover:bg-emerald-500/[0.06] cursor-pointer transition-all duration-300"
                         @click="selectedDriverInArchive = archive">
                         <td class="px-8 py-7" @click.stop="toggleSelect(archive.id)">
                            <div class="w-5 h-5 rounded border-2 border-emerald-500/20 group-hover:border-emerald-500/40 flex items-center justify-center transition-all" :class="selectedArchives.includes(archive.id) ? 'border-emerald-500 bg-emerald-500/10' : ''">
                               <div v-if="selectedArchives.includes(archive.id)" class="w-2.5 h-2.5 bg-emerald-500 rounded-sm"></div>
                            </div>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span class="text-[15px] font-mono font-black text-emerald-600/60 group-hover:text-emerald-500 transition-colors">{{ archive.date.substring(0, 7) }}</span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div class="flex items-center justify-center gap-4">
                               <img :src="archive.avatar" class="w-12 h-12 rounded-2xl object-cover shadow-lg group-hover:rotate-3 transition-all grayscale group-hover:grayscale-0" />
                               <div class="text-left">
                                  <div class="text-base font-black tracking-tight">{{ archive.name }}</div>
                                  <div class="text-[10px] font-mono opacity-30 mt-0.5 uppercase tracking-tighter">{{ archive.id }}</div>
                               </div>
                            </div>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span class="text-2xl font-mono font-black italic drop-shadow-sm" :class="archive.score >= 90 ? 'text-emerald-500' : (archive.score >= 70 ? 'text-amber-500' : 'text-rose-500')">
                               {{ archive.score }}%
                            </span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span :class="['px-5 py-2 rounded-full text-[11px] font-black tracking-widest border border-current shadow-sm',
                               archive.level === '安全' ? 'bg-emerald-500/5 text-emerald-600 border-emerald-500/10' : (archive.level === '中风险' ? 'bg-amber-500/5 text-amber-600 border-amber-500/10' : 'bg-rose-500/5 text-rose-600 border-rose-500/10')]">
                               {{ archive.level }}
                            </span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div v-if="archive.id === 'REP-004'" class="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-rose-500/10 text-rose-500 text-[11px] font-black animate-pulse">
                               <AlertCircle :size="12" /> 未读
                            </div>
                            <span v-else class="text-[11px] font-bold opacity-30">{{ archive.date.split(' ')[0] }} <span class="opacity-40 ml-1">Read</span></span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div class="flex items-center justify-center">
                               <button class="w-12 h-12 rounded-xl bg-emerald-500/5 border border-emerald-500/10 flex items-center justify-center text-emerald-500/40 group-hover:bg-emerald-600 group-hover:text-white group-hover:border-emerald-600 transition-all duration-500 shadow-md transform group-hover:rotate-6">
                                  <Eye :size="20" />
                                </button>
                            </div>
                         </td>
                      </tr>
                   </tbody>
                </table>
             </div>

             <!-- Pagination Footer -->
             <div class="px-12 py-8 border-t border-white/5 flex items-center justify-between">
                <p class="text-[12px] font-bold opacity-40 text-current">显示 {{ (archiveCurrentPage - 1) * archivePageSize + 1 }} 至 {{ Math.min(archiveCurrentPage * archivePageSize, filteredArchives.length) }} 条，共 {{ filteredArchives.length }} 条记录</p>
                <div class="flex items-center gap-2">
                   <button @click="archiveCurrentPage > 1 && archiveCurrentPage--" :disabled="archiveCurrentPage === 1" :class="['p-3 rounded-xl border transition-all', archiveCurrentPage === 1 ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 text-blue-600']">
                      <SkipBack :size="16" />
                   </button>
                   <div class="flex items-center gap-1.5 mx-2">
                      <template v-for="p in totalArchivePages" :key="p">
                        <button v-if="Math.abs(p - archiveCurrentPage) < 3 || p === 1 || p === totalArchivePages" @click="archiveCurrentPage = p" :class="['w-10 h-10 rounded-xl text-[12px] font-black border transition-all', archiveCurrentPage === p ? 'bg-blue-600 border-blue-600 text-white shadow-lg' : 'border-black/5 opacity-40']">{{ p }}</button>
                        <span v-else-if="(p === 2 && archiveCurrentPage > 4) || (p === totalArchivePages - 1 && archiveCurrentPage < totalArchivePages - 3)" class="text-white/20 px-1">...</span>
                      </template>
                   </div>
                   <button @click="archiveCurrentPage < totalArchivePages && archiveCurrentPage++" :disabled="archiveCurrentPage === totalArchivePages" :class="['p-3 rounded-xl border transition-all', archiveCurrentPage === totalArchivePages ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 text-blue-600']">
                      <SkipForward :size="16" />
                   </button>
                </div>
             </div>
          </div>
       </div>

       <!-- 档案详情 -->
       <div v-else class="flex-1 flex flex-col h-full overflow-hidden animate-fade-in relative pb-10">
          <div v-if="internalActiveSubTab !== 'monthly'" class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
             <div class="flex items-center gap-4">
                <button @click="selectedDriverInArchive = null" class="p-2 rounded-xl hover:bg-black/5 transition-all text-emerald-600">
                   <ArrowLeft :size="20" />
                </button>
                <div class="h-4 w-px bg-current opacity-10"></div>
                <div class="flex flex-col">
                   <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">正在查看存档</span>
                   <span class="text-xs font-bold">{{ selectedDriverInArchive.name }} 的安全档案</span>
                </div>
             </div>
             <div class="flex items-center gap-3">
                <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Printer :size="16" /></button>
                <button @click="shareReport(selectedDriverInArchive.name + ' 安全档案')" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Share2 :size="16" /></button>
                <button @click="exportReport(selectedDriverInArchive.name + ' 安全档案')" class="px-5 py-2 bg-emerald-600 text-white rounded-lg text-[11px] font-black uppercase hover:scale-105 active:scale-95 transition-all shadow-lg border border-white/10">导出 PDF</button>
             </div>
          </div>
          <div v-else class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
             <div class="flex items-center gap-4">
                <div class="p-2 rounded-xl bg-blue-500/10 text-blue-600">
                   <Calendar :size="20" />
                </div>
                <div class="h-4 w-px bg-current opacity-10"></div>
                <div class="flex flex-col">
                   <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">月度安全报告</span>
                   <span class="text-xs font-bold">2026年04月 综合安全审计报告</span>
                </div>
             </div>
             <div class="flex items-center gap-3">
                <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Printer :size="16" /></button>
                <button @click="shareReport('2026年04月月度安全报告')" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Share2 :size="16" /></button>
                <button @click="exportReport('2026年04月月度安全报告')" class="px-5 py-2 bg-blue-600 text-white rounded-lg text-[11px] font-black uppercase hover:scale-105 active:scale-95 transition-all shadow-lg border border-white/10">导出报告</button>
             </div>
          </div>
          <div :class="['flex-1 overflow-y-auto no-scrollbar py-12', currentTheme === 'snow' ? 'bg-[#fafafa]' : 'bg-black/40']">
             <div :class="['max-w-[1000px] min-w-[700px] mx-auto shadow-2xl border min-h-[1200px] p-24 relative overflow-hidden transition-all duration-700', 
                           currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-900' : 'bg-slate-900 border-white/10 text-slate-100']">
                <div class="space-y-12">
                   <div :class="['flex justify-between items-start border-b pb-12 mb-12', 
                                 currentTheme === 'snow' ? 'border-slate-100' : 'border-white/5']">
                      <div class="flex gap-10">
                         <img :src="selectedDriverInArchive.avatar" :class="['w-32 h-32 rounded-2xl object-cover shadow-xl border-4', 
                                                                             currentTheme === 'snow' ? 'border-slate-50' : 'border-white/5']" />
                         <div class="space-y-4">
                            <h1 :class="['text-4xl font-bold tracking-tight text-left', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ selectedDriverInArchive.name }}</h1>
                            <div class="flex flex-wrap gap-3">
                               <span class="px-3 py-1 rounded bg-slate-900 text-white text-[10px] font-mono font-black uppercase tracking-widest">{{ selectedDriverInArchive.id }}</span>
                               <span :class="['px-3 py-1 rounded text-[10px] font-black uppercase tracking-widest border', 
                                             archiveLevel === 'safe' ? 'bg-emerald-50 text-emerald-700 border-emerald-100' : 
                                             archiveLevel === 'medium' ? 'bg-amber-50 text-amber-700 border-amber-100' : 
                                             'bg-rose-50 text-rose-700 border-rose-100']">状态：{{ selectedDriverInArchive.level }}</span>
                               <span :class="['px-3 py-1 rounded text-[10px] font-black uppercase tracking-widest border', 
                                             currentTheme === 'snow' ? 'bg-slate-100 text-slate-500' : 'bg-white/5 text-white/40']">分值：{{ selectedDriverInArchive.score }}%</span>
                            </div>
                            <p class="text-[11px] font-medium opacity-40 font-mono italic">REPORT TIMESTAMP: {{ selectedDriverInArchive.date }}</p>
                         </div>
                      </div>
                   </div>
                   <div class="flex-1 leading-relaxed space-y-16 text-[15px]">
                      <section>
                         <h2 :class="['text-xl font-bold mb-8 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-emerald-500 font-mono italic">#</span> 驾驶行为深度解构</h2>
                         <p class="opacity-80 leading-7 mb-8 indent-8">{{ selectedDriverInArchive.summary || `驾驶行为状态被研判为 【${selectedDriverInArchive.level}】。` }}</p>
                         <div class="grid grid-cols-3 gap-6 text-center">
                            <div v-for="(val, key) in {'专注度': '98%', '疲劳度': '2%', '违规数': '0'}" :key="key" 
                                  :class="['p-6 rounded-2xl border flex flex-col items-center gap-2', 
                                           currentTheme === 'snow' ? 'bg-slate-50 border-slate-100' : 'bg-white/5 border-white/5']">
                               <span class="text-[10px] font-black opacity-40 uppercase tracking-widest">{{ key }}</span>
                               <span :class="['text-xl font-mono font-bold', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ val }}</span>
                            </div>
                         </div>
                      </section>
                      <section>
                         <h2 :class="['text-xl font-bold mb-8 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-emerald-500 font-mono italic">##</span> 近期核心风险预警</h2>
                         <div class="space-y-4">
                            <div v-for="risk in ['长时中度疲劳风险倾向', '头部大幅度偏离', '夜间高频生理性眨眼']" :key="risk" 
                                  :class="['flex items-center gap-6 p-6 rounded-2xl border group transition-all', 
                                           currentTheme === 'snow' ? 'bg-white border-slate-100' : 'bg-white/5 border-white/5']">
                               <div class="w-2 h-2 rounded-full bg-amber-400"></div>
                               <span class="text-[14px] font-medium opacity-80">{{ risk }}</span>
                               <span class="ml-auto text-[10px] font-bold opacity-20 uppercase tracking-widest">TELEMETRY DETECTED</span>
                            </div>
                         </div>
                      </section>
                      <section :class="['opacity-20 border-t pt-12 flex justify-between items-center text-[10px] font-mono', 
                                       currentTheme === 'snow' ? 'border-slate-100' : 'border-white/5']">
                         <span>© 2026 Vision Intelligence Safety Systems</span>
                         <span>CONFIDENTIAL DOCUMENT</span>
                      </section>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- 3. 车队详细报告主体 -->
    <div v-else-if="internalActiveSubTab === 'fleet'" class="flex-1 flex flex-col h-full overflow-hidden animate-fade-in relative pb-10">
       <div class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
          <div class="flex gap-1 p-1 bg-black/5 rounded-xl">
             <button v-for="t in [{id: 'day', label: '今日'}, {id: 'week', label: '本周'}, {id: 'month', label: '月度'}, {id: 'year', label: '年度'}]" :key="t.id" @click="handleFleetTypeChange(t.id as any)" :class="['px-5 py-1.5 rounded-lg text-[11px] font-black transition-all italic tracking-wider', fleetReportType === t.id ? 'bg-white shadow-sm text-rose-600' : 'opacity-40']">{{ t.label }}</button>
          </div>
          <div class="flex items-center gap-3">
             <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 text-black"><Printer :size="16" /></button>
             <button @click="shareReport(generatedFleetReport.title)" class="p-2 rounded-lg hover:bg-black/5 opacity-40 text-black"><Share2 :size="16" /></button>
             <button @click="generateReport" class="px-5 py-2 bg-black text-white rounded-lg text-[11px] font-black uppercase hover:scale-105 active:scale-95 transition-all shadow-lg border border-white/10 outline-none">重新生成审计</button>
          </div>
       </div>
       <div :class="['flex-1 overflow-y-auto no-scrollbar py-12', currentTheme === 'snow' ? 'bg-[#fafafa]' : 'bg-black/40']">
          <div v-if="isGeneratingReport" :class="['absolute inset-0 z-50 flex flex-col items-center justify-center space-y-8 animate-fade-in', 
                                                  currentTheme === 'snow' ? 'bg-white/95' : 'bg-slate-900/95']">
             <div class="w-16 h-16 border-2 border-rose-500/20 rounded-full border-t-rose-600 animate-spin"></div>
             <p class="text-xs font-black uppercase tracking-[0.3em] text-rose-600">正在重组行为数据...</p>
          </div>
          <div :class="['max-w-[1000px] min-w-[700px] mx-auto shadow-2xl border min-h-[1200px] p-24 flex flex-col transition-all duration-700', 
                        currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-900' : 'bg-slate-900 border-white/10 text-slate-100']">
             <div class="space-y-12">
                <div :class="['space-y-8 border-b pb-12 mb-12', currentTheme === 'snow' ? 'border-slate-100' : 'border-white/5']">
                   <h1 :class="['text-3xl font-bold tracking-tight leading-tight', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ generatedFleetReport.title }}</h1>
                   <div class="grid grid-cols-4 gap-8">
                      <div v-for="(val, label) in { '全域合规': generatedFleetReport.complianceRate, '审计次数': '2.4w', '风险拦截': generatedFleetReport.riskCount, '综合得分': '9.4' }" :key="label">
                         <p class="text-[10px] font-bold opacity-40 uppercase tracking-widest mb-1">{{ label }}</p>
                         <p class="text-lg font-mono font-bold tracking-tight">{{ val }}</p>
                      </div>
                   </div>
                </div>
                <div class="leading-relaxed space-y-12 text-[15px] text-left">
                   <section>
                      <h2 :class="['text-xl font-bold mb-6 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-rose-500 font-mono italic">#</span> 执行摘要</h2>
                      <p class="opacity-80 leading-7 indent-8">{{ generatedFleetReport.executiveSummary }}</p>
                   </section>
                   <section>
                      <h2 :class="['text-xl font-bold mb-6 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-rose-500 font-mono italic">##</span> 核心发现矩阵</h2>
                      <div class="grid grid-cols-1 gap-6">
                         <div v-for="finding in generatedFleetReport.keyFindings" :key="finding.tag" 
                               :class="['p-6 rounded-xl border', currentTheme === 'snow' ? 'border-slate-100 bg-slate-50/50' : 'border-white/5 bg-white/5']">
                            <span class="text-[10px] font-black px-2 py-0.5 rounded bg-slate-900 text-white uppercase tracking-widest mb-4 inline-block">{{ finding.tag }}</span>
                            <p class="font-medium tracking-tight opacity-90">{{ finding.content }}</p>
                         </div>
                      </div>
                   </section>
                </div>
             </div>
          </div>
       </div>
    </div>
  </div>
</template>

<style scoped>
.animate-fade-in {
  animation: fadeIn 0.8s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}
@keyframes fadeIn {
  from { opacity: 0; transform: translateY(30px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}
.no-scrollbar::-webkit-scrollbar {
  display: none;
}
</style>
